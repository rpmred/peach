import Foundation
import PeachAgent
import PeachBrowserCore
import PeachBrowserUI
import WebKit
import XCTest

@MainActor
private final class VerifiedTestPresenceAuth: PresenceAuthenticator {
    var callCount = 0
    func authenticate(reason: String) async -> String? { callCount += 1; return "pr-test-biometric-\(callCount)" }
}

private final class UITestE2EServer {
    let origin: String
    private let process: Process

    init() throws {
        let root = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
        let venvPy = root.appendingPathComponent(".venv/bin/python").path
        let useVenv = FileManager.default.isExecutableFile(atPath: venvPy)
        let serverPy = root.appendingPathComponent("peach-code/e2e-sites/server.py").path
        let proc = Process()
        proc.executableURL = URL(fileURLWithPath: useVenv ? venvPy : "/usr/bin/env")
        proc.arguments = useVenv ? [serverPy, "--port", "0", "--secondary-port", "0"] : ["python3", serverPy, "--port", "0", "--secondary-port", "0"]
        let outPipe = Pipe(); proc.standardOutput = outPipe; proc.standardError = FileHandle.nullDevice
        try proc.run(); self.process = proc
        var data = Data(); let fh = outPipe.fileHandleForReading
        while true { let c = fh.readData(ofLength: 1); if c.isEmpty || c.first == UInt8(ascii: "\n") { break }; data.append(c) }
        let obj = try JSONSerialization.jsonObject(with: data) as? [String: String]
        guard let o = obj?["origin"] else { proc.terminate(); throw NSError(domain: "UITestE2EServer", code: 1) }
        self.origin = o
    }
    deinit { if process.isRunning { process.terminate(); process.waitUntilExit() } }

    func reset() async throws {
        var req = URLRequest(url: URL(string: "\(origin)/__e2e/reset")!); req.httpMethod = "POST"
        _ = try await URLSession.shared.data(for: req)
    }
    func state() async throws -> [String: Any] {
        let (data, _) = try await URLSession.shared.data(from: URL(string: "\(origin)/__e2e/state")!)
        return (try JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
    }
}

@MainActor
final class BrowserUITests: XCTestCase {
    private static var server: UITestE2EServer!
    private static let judgePass = "{\"success\":true,\"key_points\":[{\"point\":\"Verified\",\"shown\":true}]}"
    override class func setUp() { super.setUp(); server = try! UITestE2EServer() }
    override class func tearDown() { server = nil; super.tearDown() }
    override func setUp() async throws { try await super.setUp(); try await Self.server.reset() }

    private func makeRouter(_ handler: @escaping (ModelRequest) -> String) -> ModelRouter {
        ModelRouter(policy: RoutingPolicy.LocalOnly.shared, local: LocalModelBackend(adapter: ReplayScriptedModelAdapter(handler: handler)), remote: nil, consent: RemoteEgressConsent(granted: false, consentId: "", allowedOrigins: [], allowAccountPages: false))
    }

    private func saveScreenshotIfConfigured(_ win: OffscreenBrowserWindow, name: String) async throws {
        guard let dir = ProcessInfo.processInfo.environment["PEACH_SCREENSHOT_DIR"], !dir.isEmpty else { return }
        let url = URL(fileURLWithPath: dir).appendingPathComponent(name)
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try await win.captureFullWindowPNG().write(to: url)
    }

    func testViewportDominanceLayoutAndTabNavControls() async throws {
        let controller = BrowserWorkspaceController(websiteDataStore: .nonPersistent())
        let win = OffscreenBrowserWindow(controller: controller, size: CGSize(width: 1280, height: 800))
        defer { win.close() }

        controller.addressDraft = "\(Self.server.origin)/store/"
        await controller.navigateToAddressDraft()
        await win.pumpLayout()

        // 1. Collapsed Agent Rail: dominant >= 70% window area and >= 300px height.
        let collapsedRaw = await win.measureViewport()
        let collapsed = try XCTUnwrap(collapsedRaw)
        XCTAssertGreaterThanOrEqual(collapsed.webViewFrame.height, 300)
        XCTAssertGreaterThanOrEqual(collapsed.areaRatio, 0.70, "Collapsed viewport area ratio \(collapsed.areaRatio) < 0.70")
        XCTAssertFalse(win.allButtonTitles().contains("Hide Rail"))
        try await saveScreenshotIfConfigured(win, name: "macos_normal_browsing.png")

        // 2. Toggle Agent Rail via real mouse click on icon button and assert STILL >= 70% area and >= 300px height.
        let toggled = await win.clickControl("toggle-agent-rail")
        XCTAssertTrue(toggled); XCTAssertTrue(controller.isRailVisible)
        let expandedRaw = await win.measureViewport()
        let expanded = try XCTUnwrap(expandedRaw)
        XCTAssertGreaterThanOrEqual(expanded.webViewFrame.height, 300)
        XCTAssertGreaterThanOrEqual(expanded.areaRatio, 0.70, "Expanded viewport area ratio \(expanded.areaRatio) < 0.70")
        XCTAssertFalse(win.allButtonTitles().contains("Hide Rail"))

        // 3. Real tap-through multi-tab & navigation buttons (New Tab, Switch, Close, Back, Forward, Reload).
        let firstTabId = controller.activeTabId
        let openedTab = await win.clickControl("new-tab-button")
        XCTAssertTrue(openedTab); XCTAssertEqual(controller.tabs.count, 2)
        let secondTabId = controller.activeTabId
        XCTAssertNotEqual(firstTabId, secondTabId)

        controller.addressDraft = "\(Self.server.origin)/replay/"
        await controller.navigateToAddressDraft()
        XCTAssertTrue(controller.activeTab.urlString.hasSuffix("/replay/"))
        controller.addressDraft = "\(Self.server.origin)/replay/plans/solo"
        await controller.navigateToAddressDraft()
        XCTAssertTrue(controller.activeTab.urlString.hasSuffix("/replay/plans/solo"))

        let clickedBack = await win.clickControl("nav-back")
        XCTAssertTrue(clickedBack)
        try? await Task.sleep(nanoseconds: 300_000_000)
        XCTAssertTrue(controller.activeTab.urlString.hasSuffix("/replay/"))

        let clickedForward = await win.clickControl("nav-forward")
        XCTAssertTrue(clickedForward)
        try? await Task.sleep(nanoseconds: 300_000_000)
        XCTAssertTrue(controller.activeTab.urlString.hasSuffix("/replay/plans/solo"))

        let clickedReload = await win.clickControl("nav-reload")
        XCTAssertTrue(clickedReload)
        try? await Task.sleep(nanoseconds: 300_000_000)
        let selectedFirst = await win.clickControl("select-tab-\(firstTabId)")
        XCTAssertTrue(selectedFirst); XCTAssertEqual(controller.activeTabId, firstTabId)
        let closedSecond = await win.clickControl("close-tab-\(secondTabId)")
        XCTAssertTrue(closedSecond); XCTAssertEqual(controller.tabs.count, 1)

        // 4. Verify Model configuration wiring (local + remote provider/key/consent) updates active router cleanly.
        var cfg = controller.modelConfig
        cfg.localEndpointURL = "http://127.0.0.1:18080/v1/chat/completions"
        cfg.localModelName = "local-model"
        cfg.remoteEndpointURL = "https://api.example/v1/chat/completions"
        cfg.remoteModelName = "remote-model"
        cfg.remoteApiKey = "sk-test-key"
        cfg.remoteConsentId = "consent-1"
        controller.applyModelConfiguration(cfg)
        XCTAssertTrue(controller.activeTab.session.router.local?.isAvailable() == true)
        XCTAssertNotNil(controller.activeTab.session.router.remote)
        XCTAssertTrue(controller.activeTab.session.router.consent.granted)
    }

    func testAgentRailLiveTapThroughRunStopTakeOverApproveDenyAndPresence() async throws {
        let auth = VerifiedTestPresenceAuth()
        var step = 0
        weak var controllerRef: BrowserWorkspaceController?
        let controller = BrowserWorkspaceController(presenceAuthenticator: auth, websiteDataStore: .nonPersistent()) { _ in
            self.makeRouter { req in
                if req.isJudge { return Self.judgePass }
                step += 1
                if step == 1 { return "{\"action\":\"click\",\"ref\":\"Essential only\"}" }
                if step == 2 {
                    let refs = (controllerRef?.activeTab.session.lastSurfaceObservation?.message.elements ?? [])
                        .filter { $0.role == "link" && $0.name == "Details" }.map { "\"\($0.ref)\"" }.joined(separator: ",")
                    return "{\"action\":\"get\",\"refs\":[\(refs)]}"
                }
                return "{\"action\":\"finish\",\"text\":\"Solo Plan is cheapest at $9/month.\"}"
            }
        }
        controllerRef = controller
        let win = OffscreenBrowserWindow(controller: controller, size: CGSize(width: 1280, height: 800))
        defer { win.close() }

        // 1. Live Run button tap on /replay/ -> Agent Rail active screenshot.
        controller.addressDraft = "\(Self.server.origin)/replay/"
        await controller.navigateToAddressDraft()
        controller.isRailVisible = true
        controller.taskDraft = "Find the cheapest monthly plan on \(Self.server.origin)/replay/"
        let clickedRun = await win.clickControl("agent-run-button")
        XCTAssertTrue(clickedRun)
        for _ in 0..<25 where controller.activeTab.session.finishedOutcome == nil {
            try? await Task.sleep(nanoseconds: 100_000_000)
        }
        await win.pumpLayout()
        XCTAssertEqual(controller.activeTab.session.finishedOutcome, "done")
        XCTAssertTrue(controller.activeTab.session.finishedText?.contains("Solo Plan") == true)
        try await saveScreenshotIfConfigured(win, name: "macos_agent_rail_active.png")

        // 2. Live Confirm Presence + real order creation on /store/cart (task k-2 with spend grant).
        try await controller.activeTab.surface.load(url: URL(string: "\(Self.server.origin)/store/product/kettle-gooseneck")!)
        let prodObs = try await controller.activeTab.surface.observe(observationId: "o-ui-1", limit: 6000, includePicture: false, hostTools: [])
        let addRef = try XCTUnwrap(prodObs.message.elements.first { $0.name == "Add to cart" }?.ref)
        _ = await controller.activeTab.surface.execute(proposal: PeachHostBridge.Companion.shared.clickProposal(id: "p-add", observationId: "o-ui-1", ref: addRef), observation: prodObs.message, presenceProofId: nil, maySend: true)
        controller.syncAddressBar()

        var payStep = 0
        controller.activeTab.session.router = makeRouter { req in
            if req.isJudge { return Self.judgePass }
            payStep += 1
            return payStep == 1 ? "{\"action\":\"click\",\"ref\":\"Pay now\"}" : "{\"action\":\"finish\",\"text\":\"Order confirmed.\"}"
        }
        let spendGrant = PeachHostBridge.Companion.shared.grant(id: "g-ui-pay", task: "k-2", origins: [Self.server.origin], allows: ["read", "navigate", "interact", "submit"], account: false, expires: "2099-01-01T00:00:00Z", spendMax: "50.00", spendCurrency: "USD")
        controller.taskDraft = "Pay for kettle on \(Self.server.origin)/store/cart"
        await controller.runTask(maxSteps: 8, maxMinutes: 5, grant: spendGrant)
        await win.pumpLayout()
        XCTAssertEqual(controller.activeTab.session.phase, AgentPhase.AWAITING_PRESENCE)
        XCTAssertEqual(controller.activeTab.session.pendingGate?.kind, "presence")
        try await saveScreenshotIfConfigured(win, name: "macos_approval_takeover.png")

        let clickedPresence = await win.clickControl("agent-confirm-presence-button")
        XCTAssertTrue(clickedPresence)
        for _ in 0..<20 where controller.activeTab.session.finishedOutcome == nil {
            try? await Task.sleep(nanoseconds: 100_000_000)
        }
        XCTAssertEqual(auth.callCount, 1)
        let stPay = try await Self.server.state()
        XCTAssertEqual((stPay["orders"] as? [Any])?.count, 1)

        // 3. Live Deny, Approve, Take Over, Return to Agent, and Stop on /tools/ (tasks k-3 & k-4).
        try await controller.activeTab.surface.load(url: URL(string: "\(Self.server.origin)/tools/")!)
        controller.activeTab.session.router = makeRouter { req in
            if req.isJudge { return Self.judgePass }
            return "{\"action\":\"invoke_tool\",\"tool\":\"lookup_shipping_quote\",\"arguments\":{\"postal_code\":\"94107\"}}"
        }
        let acctRead3 = PeachHostBridge.Companion.shared.grant(id: "g-ui-t3", task: "k-3", origins: [Self.server.origin], allows: ["read", "interact"], account: true, expires: "2099-01-01T00:00:00Z", spendMax: nil, spendCurrency: nil)
        controller.taskDraft = "Look up shipping quote on \(Self.server.origin)/tools/"
        await controller.runTask(maxSteps: 8, maxMinutes: 5, grant: acctRead3)
        await win.pumpLayout()
        XCTAssertEqual(controller.activeTab.session.phase, AgentPhase.AWAITING_APPROVAL)
        XCTAssertEqual(controller.activeTab.session.pendingGate?.kind, "approval")
        let clickedDeny = await win.clickControl("agent-deny-button")
        XCTAssertTrue(clickedDeny)
        try? await Task.sleep(nanoseconds: 300_000_000)
        XCTAssertNil(controller.activeTab.session.pendingGate)
        if controller.activeTab.session.activeTaskId != nil { await controller.stopTask() }

        let acctRead4 = PeachHostBridge.Companion.shared.grant(id: "g-ui-t4", task: "k-4", origins: [Self.server.origin], allows: ["read", "interact"], account: true, expires: "2099-01-01T00:00:00Z", spendMax: nil, spendCurrency: nil)
        var t4Step = 0
        controller.activeTab.session.router = makeRouter { req in
            if req.isJudge { return Self.judgePass }
            t4Step += 1
            return t4Step == 1 ? "{\"action\":\"invoke_tool\",\"tool\":\"lookup_shipping_quote\",\"arguments\":{\"postal_code\":\"94107\"}}" : "{\"action\":\"ask\",\"text\":\"Need anything else?\"}"
        }
        await controller.runTask(maxSteps: 8, maxMinutes: 5, grant: acctRead4)
        await win.pumpLayout()
        XCTAssertEqual(controller.activeTab.session.pendingGate?.kind, "approval")
        let clickedApprove = await win.clickControl("agent-approve-button")
        XCTAssertTrue(clickedApprove)
        for _ in 0..<20 where controller.activeTab.session.pendingQuestion == nil {
            try? await Task.sleep(nanoseconds: 100_000_000)
        }
        let stTools = try await Self.server.state()
        XCTAssertGreaterThanOrEqual((stTools["tool_invocations"] as? [Any])?.count ?? 0, 1)

        let clickedTakeOver = await win.clickControl("agent-takeover-button")
        XCTAssertTrue(clickedTakeOver)
        try? await Task.sleep(nanoseconds: 200_000_000)
        XCTAssertTrue(controller.activeTab.session.userHasControl)
        XCTAssertEqual(controller.activeTab.session.phase, AgentPhase.AWAITING_PERSON)

        let clickedReturn = await win.clickControl("agent-takeover-button")
        XCTAssertTrue(clickedReturn)
        try? await Task.sleep(nanoseconds: 300_000_000)
        XCTAssertFalse(controller.activeTab.session.userHasControl)

        let clickedStop = await win.clickControl("agent-stop-button")
        XCTAssertTrue(clickedStop)
        for _ in 0..<20 where controller.activeTab.session.finishedOutcome == nil {
            try? await Task.sleep(nanoseconds: 100_000_000)
        }
        XCTAssertEqual(controller.activeTab.session.finishedOutcome, "stopped")
        XCTAssertEqual(controller.activeTab.session.phase, AgentPhase.FINISHED)
    }
}

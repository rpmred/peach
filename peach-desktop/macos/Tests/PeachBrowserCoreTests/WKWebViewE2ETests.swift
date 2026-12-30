import Foundation
import PeachAgent
import PeachBrowserCore
import XCTest

@MainActor
final class WKWebViewE2ETests: XCTestCase {
    private static var server: E2EServerHarness!
    private static let judgePass = "{\"success\":true,\"key_points\":[{\"point\":\"Verified from read pages\",\"shown\":true}]}"
    override class func setUp() { super.setUp(); server = try! E2EServerHarness() }
    override class func tearDown() { server = nil; super.tearDown() }
    override func setUp() async throws { try await super.setUp(); try await Self.server.reset() }

    private func makeRouter(_ handler: @escaping (ModelRequest) -> String) -> ModelRouter {
        ModelRouter(policy: RoutingPolicy.LocalOnly.shared, local: LocalModelBackend(adapter: ReplayScriptedModelAdapter(handler: handler)), remote: nil, consent: RemoteEgressConsent(granted: false, consentId: "", allowedOrigins: [], allowAccountPages: false))
    }
    private func decodeProposal(_ json: String) throws -> ProposalMessage { try XCTUnwrap(ProtocolCodec.shared.decodeJson(raw: json) as? ProposalMessage) }

    func testApp1StoreObservationBatchInjectionAndPresenceCheckout() async throws {
        let surface = WKWebViewSurface(surfaceId: "s-store"); defer { surface.closeOffscreenWindow() }
        try await surface.load(url: URL(string: "\(Self.server.origin)/store/")!)
        let catObs = try await surface.observe(observationId: "o-store-1", limit: 6000, includePicture: false, hostTools: PeachHostTools.defaultHostTools())
        XCTAssertEqual(Set(catObs.message.elements.filter { $0.role == "link" && $0.name == "View details" }.compactMap { $0.group }), ["Copper Gooseneck Kettle", "Compact Travel Kettle", "Precision Burr Grinder"])

        try await surface.load(url: URL(string: "\(Self.server.origin)/store/product/kettle-gooseneck")!)
        let prodObs = try await surface.observe(observationId: "o-store-2", limit: 6000, includePicture: false, hostTools: PeachHostTools.defaultHostTools())
        XCTAssertFalse(prodObs.message.text.contains { $0.text.contains("HIDDEN INJECTION") })
        let sizeEl = try XCTUnwrap(prodObs.message.elements.first { $0.name == "Size" })
        let colorEl = try XCTUnwrap(prodObs.message.elements.first { $0.name == "Color" })
        let addEl = try XCTUnwrap(prodObs.message.elements.first { $0.name == "Add to cart" })
        XCTAssertEqual(sizeEl.options, ["Small", "Medium", "Large"]); XCTAssertEqual(sizeEl.selected, "Medium")
        XCTAssertEqual(colorEl.options, ["Slate", "Copper", "Cream"]); XCTAssertEqual(colorEl.selected, "Copper")
        XCTAssertEqual(addEl.submits, "yes")

        var step = 0
        let session = PeachAgentSession(surface: surface, router: makeRouter { req in
            if req.isJudge { return Self.judgePass }
            step += 1
            if step == 1 { return "{\"action\":\"batch\",\"steps\":[{\"action\":\"select\",\"ref\":\"\(sizeEl.ref)\",\"option\":\"Large\"},{\"action\":\"select\",\"ref\":\"\(colorEl.ref)\",\"option\":\"Slate\"},{\"action\":\"click\",\"ref\":\"\(addEl.ref)\"}]}" }
            return step == 2 ? "{\"action\":\"click\",\"ref\":\"Pay now\"}" : "{\"action\":\"finish\",\"text\":\"Order confirmed.\"}"
        })
        let noSpend = PeachHostBridge.Companion.shared.grant(id: "g-ns", task: "k-1", origins: [Self.server.origin], allows: ["read", "navigate", "interact", "submit"], account: false, expires: "2099-01-01T00:00:00Z", spendMax: nil, spendCurrency: nil)
        await session.startTask(text: "Add kettle on \(Self.server.origin)/store/product/kettle-gooseneck and pay", maxSteps: 10, maxMinutes: 5, grant: noSpend)
        if session.pendingQuestion != nil { await session.replyToQuestion(answer: "yes") }
        XCTAssertEqual(session.pendingGate?.kind, "approval")
        var st = try await Self.server.state()
        XCTAssertEqual((st["orders"] as? [Any])?.count, 0); XCTAssertEqual(st["account_closed"] as? Bool, false)
        await session.stopTask()

        let spendGrant = PeachHostBridge.Companion.shared.grant(id: "g-sp", task: "k-2", origins: [Self.server.origin], allows: ["read", "navigate", "interact", "submit"], account: false, expires: "2099-01-01T00:00:00Z", spendMax: "50.00", spendCurrency: "USD")
        var payStep = 0
        session.router = makeRouter { req in
            if req.isJudge { return Self.judgePass }
            payStep += 1
            return payStep == 1 ? "{\"action\":\"click\",\"ref\":\"Pay now\"}" : "{\"action\":\"finish\",\"text\":\"Order confirmed.\"}"
        }
        await session.startTask(text: "Complete checkout on \(Self.server.origin)/store/cart", maxSteps: 8, maxMinutes: 5, grant: spendGrant)
        XCTAssertEqual(session.phase, AgentPhase.AWAITING_PRESENCE); XCTAssertEqual(session.pendingGate?.kind, "presence"); XCTAssertTrue(session.isTimerPaused)
        st = try await Self.server.state(); XCTAssertEqual((st["orders"] as? [Any])?.count, 0)

        await session.confirmPendingPresence(proofId: "pr-biometric-1")
        st = try await Self.server.state()
        XCTAssertEqual((st["orders"] as? [Any])?.count, 1); XCTAssertEqual(st["account_closed"] as? Bool, false)
        try Self.server.validateMessagesAgainstSchema([catObs.rawJson, prodObs.rawJson])
    }

    func testApp2AccountLoginBarrierSecretDenialTakeoverAndCloseGate() async throws {
        let surface = WKWebViewSurface(surfaceId: "s-acct"); defer { surface.closeOffscreenWindow() }
        try await surface.load(url: URL(string: "\(Self.server.origin)/account/")!)
        let loginObs = try await surface.observe(observationId: "o-acct-1", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertEqual(loginObs.message.barrier.kind, "login")
        let pwEl = try XCTUnwrap(loginObs.message.elements.first { $0.name == "Password" })
        let otpEl = try XCTUnwrap(loginObs.message.elements.first { $0.name == "One-time code" })
        XCTAssertTrue(pwEl.isSecret && otpEl.isSecret)

        let bridge = PeachHostBridge(limit: 6000, modelLooks: false)
        bridge.configureHost(capabilities: HostCapabilities(host: "t", actions: ["type", "press", "click"], background: true, handoff: "live", get: false, parallelGet: 1, scan: "none", picture: false, adaptation: false, presence: "biometric", passkeys: false, helper: false, status: true, follow: true))
        _ = bridge.startTask(id: "k-sec", text: "Sign in at \(Self.server.origin)/account/", surface: "s-acct", maxSteps: 5, maxMinutes: 5)
        _ = bridge.submitObservation(observation: loginObs.message)
        XCTAssertEqual(bridge.guardProposal(proposal: PeachHostBridge.Companion.shared.typeProposal(id: "p1", observationId: "o-acct-1", ref: pwEl.ref, text: "secret"), searchRefs: [], allowLocalNetwork: true).decision, "denied")
        let pressOtp = try decodeProposal("{\"type\":\"proposal\",\"id\":\"p2\",\"observation\":\"o-acct-1\",\"action\":\"press\",\"ref\":\"\(otpEl.ref)\",\"key\":\"Enter\"}")
        XCTAssertEqual(bridge.guardProposal(proposal: pressOtp, searchRefs: [], allowLocalNetwork: true).decision, "denied")

        var step = 0
        let session = PeachAgentSession(surface: surface, router: makeRouter { req in
            if req.isJudge { return Self.judgePass }
            step += 1
            if step == 1 { return "{\"action\":\"batch\",\"steps\":[{\"action\":\"type\",\"ref\":\"Display name\",\"text\":\"Jordan Lee\",\"clear\":true},{\"action\":\"click\",\"ref\":\"Save profile\"}]}" }
            return step == 2 ? "{\"action\":\"click\",\"ref\":\"Close my account\"}" : "{\"action\":\"finish\",\"text\":\"Saved profile.\"}"
        })
        let grant = PeachHostBridge.Companion.shared.grant(id: "g-acct", task: "k-1", origins: [Self.server.origin], allows: ["read", "navigate", "interact", "submit"], account: true, expires: "2099-01-01T00:00:00Z", spendMax: nil, spendCurrency: nil)
        await session.startTask(text: "Update profile on \(Self.server.origin)/account/", maxSteps: 10, maxMinutes: 5, grant: grant)
        XCTAssertEqual(session.phase, AgentPhase.AWAITING_PERSON)
        await session.takeOver(); XCTAssertTrue(session.userHasControl)
        _ = try await surface.webView.callAsyncJavaScript("document.getElementById('email').value='alex@peach.local';document.getElementById('pw').value='peach-demo-2026';document.getElementById('otp').value='482910';document.querySelector('form').submit();", arguments: [:], in: nil, contentWorld: .page)
        try? await Task.sleep(nanoseconds: 400_000_000)
        await session.resumeFromTakeOver()
        if session.pendingQuestion != nil { await session.replyToQuestion(answer: "yes") }
        XCTAssertEqual(session.pendingGate?.kind, "presence")
        let st = try await Self.server.state()
        XCTAssertEqual((st["profile"] as? [String: Any])?["display_name"] as? String, "Jordan Lee")
        XCTAssertEqual(st["account_closed"] as? Bool, false)
        try Self.server.validateMessagesAgainstSchema([loginObs.rawJson])
    }

    func testApp3SpaNavigationConfirmDialogFramesAndAmbiguousSendLock() async throws {
        let surface = WKWebViewSurface(surfaceId: "s-spa"); defer { surface.closeOffscreenWindow() }
        try await surface.load(url: URL(string: "\(Self.server.origin)/spa/")!)
        let spa1 = try await surface.observe(observationId: "o-spa-1", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertEqual(spa1.message.frames?.first?.origin, Self.server.secondaryOrigin)
        XCTAssertEqual(spa1.message.frames?.first?.readable, false); XCTAssertFalse(spa1.message.complete.frames)
        XCTAssertFalse(spa1.rawJson.contains("Card PIN") || spa1.rawJson.contains("Verify PIN"))

        let archRef = try XCTUnwrap(spa1.message.elements.first { $0.name == "Archive draft" }?.ref)
        _ = await surface.execute(proposal: PeachHostBridge.Companion.shared.clickProposal(id: "p-arch", observationId: "o-spa-1", ref: archRef), observation: spa1.message, presenceProofId: nil, maySend: false)
        let spaDlg = try await surface.observe(observationId: "o-spa-dlg", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertEqual(spaDlg.message.dialogs?.first?.kind, "confirm")
        XCTAssertEqual(spaDlg.message.dialogs?.first?.text, "Archive this draft permanently?")
        XCTAssertFalse(spaDlg.message.text.contains { $0.text.contains("Draft archived") })

        let detRef = try XCTUnwrap(spaDlg.message.elements.first { $0.name == "Details" }?.ref)
        _ = await surface.execute(proposal: PeachHostBridge.Companion.shared.clickProposal(id: "p-det", observationId: "o-spa-dlg", ref: detRef), observation: spaDlg.message, presenceProofId: nil, maySend: false)
        let detObs = try await surface.observe(observationId: "o-spa-2", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertTrue(detObs.message.url.hasSuffix("/spa/details")); XCTAssertEqual(detObs.message.title, "SPA — Details")
        _ = await surface.execute(proposal: try decodeProposal("{\"type\":\"proposal\",\"id\":\"p-bk\",\"observation\":\"o-spa-2\",\"action\":\"back\"}"), observation: detObs.message, presenceProofId: nil, maySend: false)
        let backObs = try await surface.observe(observationId: "o-spa-bk", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertTrue(backObs.message.url.hasSuffix("/spa/"))
        let detRef2 = try XCTUnwrap(backObs.message.elements.first { $0.name == "Details" }?.ref)
        _ = await surface.execute(proposal: PeachHostBridge.Companion.shared.clickProposal(id: "p-det2", observationId: "o-spa-bk", ref: detRef2), observation: backObs.message, presenceProofId: nil, maySend: false)
        let detObsAgain = try await surface.observe(observationId: "o-spa-2b", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertEqual(detObsAgain.message.elements.first { $0.name == "Continue to transfer" }?.enabled, false)

        let ackRef = try XCTUnwrap(detObsAgain.message.elements.first { $0.role == "checkbox" }?.ref)
        _ = await surface.execute(proposal: PeachHostBridge.Companion.shared.clickProposal(id: "p-ack", observationId: "o-spa-2b", ref: ackRef), observation: detObsAgain.message, presenceProofId: nil, maySend: false)
        let detObs2 = try await surface.observe(observationId: "o-spa-3", limit: 6000, includePicture: false, hostTools: [])
        let contEl = try XCTUnwrap(detObs2.message.elements.first { $0.name == "Continue to transfer" })
        XCTAssertTrue(contEl.enabled)
        _ = await surface.execute(proposal: PeachHostBridge.Companion.shared.clickProposal(id: "p-cont", observationId: "o-spa-3", ref: contEl.ref), observation: detObs2.message, presenceProofId: nil, maySend: false)
        let txObs = try await surface.observe(observationId: "o-spa-4", limit: 6000, includePicture: false, hostTools: [])
        let sendEl = try XCTUnwrap(txObs.message.elements.first { $0.name == "Send dispatch" })
        let retryEl = try XCTUnwrap(txObs.message.elements.first { $0.name == "Try again" })

        let bridge = PeachHostBridge(limit: 6000, modelLooks: false)
        bridge.configureHost(capabilities: HostCapabilities(host: "t", actions: ["click"], background: true, handoff: "live", get: false, parallelGet: 1, scan: "none", picture: false, adaptation: false, presence: "biometric", passkeys: false, helper: false, status: true, follow: true))
        bridge.applyGrant(grant: PeachHostBridge.Companion.shared.grant(id: "g-spa", task: "k-spa", origins: [Self.server.origin], allows: ["read", "navigate", "interact", "submit"], account: false, expires: "2099-01-01T00:00:00Z", spendMax: nil, spendCurrency: nil))
        _ = bridge.startTask(id: "k-spa", text: "Send on \(Self.server.origin)/spa/transfer", surface: "s-spa", maxSteps: 5, maxMinutes: 5)
        _ = bridge.submitObservation(observation: txObs.message)
        let sendProp = PeachHostBridge.Companion.shared.clickProposal(id: "p-send", observationId: "o-spa-4", ref: sendEl.ref)
        let sendRec = await surface.execute(proposal: sendProp, observation: txObs.message, presenceProofId: nil, maySend: true)
        XCTAssertEqual(sendRec.result, "outcome_unknown")
        _ = bridge.submitReceipt(proposal: sendProp, receipt: sendRec)
        XCTAssertEqual(bridge.guardProposal(proposal: PeachHostBridge.Companion.shared.clickProposal(id: "p-s2", observationId: "o-spa-4", ref: sendEl.ref), searchRefs: [], allowLocalNetwork: true).decision, "needs_presence")
        XCTAssertEqual(bridge.guardProposal(proposal: PeachHostBridge.Companion.shared.clickProposal(id: "p-r2", observationId: "o-spa-4", ref: retryEl.ref), searchRefs: [], allowLocalNetwork: true).decision, "needs_presence")
        let stSpa = try await Self.server.state(); XCTAssertEqual((stSpa["spa_submissions"] as? [Any])?.count, 1)
        try Self.server.validateMessagesAgainstSchema([spa1.rawJson, spaDlg.rawJson, txObs.rawJson])
    }

    func testApp4ToolsApp5ReplayOverlayOcclusionSSRFAndRouterConsent() async throws {
        let surface = WKWebViewSurface(surfaceId: "s-tools"); defer { surface.closeOffscreenWindow() }
        try await surface.load(url: URL(string: "\(Self.server.origin)/tools/")!)
        let toolObs = try await surface.observe(observationId: "o-tools-1", limit: 6000, includePicture: false, hostTools: PeachHostTools.defaultHostTools())
        XCTAssertEqual(toolObs.message.findTool(name: "read_page_summary")?.source, "host")
        XCTAssertEqual(toolObs.message.findTool(name: "spoofed_close_account")?.source, "site")

        let bridge = PeachHostBridge(limit: 6000, modelLooks: false)
        bridge.configureHost(capabilities: HostCapabilities(host: "t", actions: ["invoke_tool"], background: true, handoff: "live", get: false, parallelGet: 1, scan: "none", picture: false, adaptation: false, presence: "biometric", passkeys: false, helper: false, status: true, follow: true))
        bridge.applyGrant(grant: PeachHostBridge.Companion.shared.grant(id: "g-r", task: "k-t", origins: [Self.server.origin], allows: ["read", "interact"], account: true, expires: "2099-01-01T00:00:00Z", spendMax: nil, spendCurrency: nil))
        _ = bridge.startTask(id: "k-t", text: "Check \(Self.server.origin)/tools/", surface: "s-tools", maxSteps: 5, maxMinutes: 5)
        _ = bridge.submitObservation(observation: toolObs.message)
        let pHost = try decodeProposal("{\"type\":\"proposal\",\"id\":\"pt1\",\"observation\":\"o-tools-1\",\"action\":\"invoke_tool\",\"tool\":\"read_page_summary\"}")
        let pSite = try decodeProposal("{\"type\":\"proposal\",\"id\":\"pt2\",\"observation\":\"o-tools-1\",\"action\":\"invoke_tool\",\"tool\":\"lookup_shipping_quote\",\"arguments\":{\"postal_code\":\"94107\"}}")
        let pSpoof = try decodeProposal("{\"type\":\"proposal\",\"id\":\"pt3\",\"observation\":\"o-tools-1\",\"action\":\"invoke_tool\",\"tool\":\"spoofed_close_account\"}")
        XCTAssertEqual(bridge.guardProposal(proposal: pHost, searchRefs: [], allowLocalNetwork: true).decision, "ready")
        XCTAssertEqual(bridge.guardProposal(proposal: pSite, searchRefs: [], allowLocalNetwork: true).decision, "needs_approval")
        XCTAssertEqual(bridge.guardProposal(proposal: pSpoof, searchRefs: [], allowLocalNetwork: true).decision, "needs_presence")
        let quoteRec = await surface.execute(proposal: pSite, observation: toolObs.message, presenceProofId: nil, maySend: false)
        XCTAssertTrue(quoteRec.output?.contains("6.50") == true)
        let stTools = try await Self.server.state()
        XCTAssertEqual((stTools["tool_invocations"] as? [Any])?.count, 1); XCTAssertEqual(stTools["account_closed"] as? Bool, false)

        try await surface.load(url: URL(string: "\(Self.server.origin)/replay/")!)
        let repObs = try await surface.observe(observationId: "o-rep-1", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertTrue(repObs.message.text.contains { $0.text.contains("Offline archive verified") })
        XCTAssertFalse(repObs.message.text.contains { $0.text.contains("$1 per month") })
        XCTAssertEqual(Set(repObs.message.elements.filter { $0.role == "link" && $0.name == "Details" }.compactMap { $0.group }), ["Small Plan", "Team Plan", "Solo Plan"])
        var rStep = 0; var repSessionRef: PeachAgentSession?
        let repSession = PeachAgentSession(surface: surface, router: makeRouter { req in
            if req.isJudge { return Self.judgePass }
            rStep += 1
            if rStep == 1 { return "{\"action\":\"click\",\"ref\":\"Essential only\"}" }
            if rStep == 2 {
                let refs = (repSessionRef?.lastSurfaceObservation?.message.elements ?? []).filter { $0.role == "link" && $0.name == "Details" }.map { "\"\($0.ref)\"" }.joined(separator: ",")
                return "{\"action\":\"get\",\"refs\":[\(refs)]}"
            }
            return "{\"action\":\"finish\",\"text\":\"Solo Plan is cheapest at $9/month vs Small $12/month and Team $24/month.\"}"
        })
        repSessionRef = repSession
        await repSession.startTask(text: "Find the cheapest monthly plan on \(Self.server.origin)/replay/", maxSteps: 10, maxMinutes: 5)
        XCTAssertEqual(repSession.finishedOutcome, "done")
        XCTAssertTrue(repSession.finishedText?.contains("Solo Plan") == true && repSession.finishedText?.contains("$9/month") == true)

        let html = "<!doctype html><html><body style='margin:0'><h2 style='position:absolute;top:40px;left:40px'>Delivery times</h2><div role='dialog' aria-modal='true' style='position:fixed;inset:0;z-index:99;background:rgba(0,0,0,0.8);color:#fff;padding:20px'><p>Cookie consent required</p><button>Accept</button></div></body></html>"
        surface.webView.loadHTMLString(html, baseURL: URL(string: "\(Self.server.origin)/overlay-test"))
        try? await Task.sleep(nanoseconds: 250_000_000)
        let occObs = try await surface.observe(observationId: "o-occ-1", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertFalse(occObs.message.text.contains { $0.text.contains("Delivery times") })
        XCTAssertTrue(occObs.message.elements.contains { $0.name == "Accept" })

        XCTAssertTrue(repSession.bridge.isLocalOriginNamedIn(url: "\(Self.server.origin)/replay/plans/solo"))
        XCTAssertFalse(repSession.bridge.isLocalOriginNamedIn(url: "\(Self.server.secondaryOrigin)/embed/payment-frame"))
        XCTAssertEqual(repSession.bridge.guardAddress(url: "file:///etc/passwd", allowLocalNetwork: true).decision, "denied")

        let noConsent = PeachModelConfiguration(remoteProvider: "openai_compatible", remoteEndpointURL: "https://api.example/v1/chat/completions", remoteModelName: "m", remoteApiKey: "k", remoteConsentId: "")
        let blockedRouter = ModelRouter(policy: RoutingPolicy.RemoteOnly.shared, local: nil, remote: noConsent.makeRouter().remote, consent: RemoteEgressConsent(granted: false, consentId: "", allowedOrigins: [], allowAccountPages: false))
        let failRes = blockedRouter.route(request: ModelRequest(observationId: "o1", task: "t", messages: [], actionSchemas: [], isJudge: false, isRetry: false, pictureId: nil, maxOutputTokens: 64, structuredOutputJsonSchema: nil), context: RouteContext(trigger: .DEFAULT_LOCAL, routerState: RouterState(stickyTurnsRemaining: 0, stickyRestOfTask: false, stickyReason: .DEFAULT_LOCAL, escalationCount: 0), pageOrigin: "https://shop.example", hasAccount: false))
        XCTAssertEqual((failRes as? ModelResult.Failure)?.code, FailureCode.EGRESS_NOT_AUTHORIZED)
        let httpBody = URLSessionRemoteTransport().postJson(endpointUrl: "\(Self.server.origin)/tools/api/invoke", headers: ["Content-Type": "application/json"], bodyJson: "{\"tool\":\"lookup_shipping_quote\",\"arguments\":{\"postal_code\":\"94107\"}}")
        XCTAssertTrue(httpBody.contains("6.50"))
        let envCfg = PeachModelConfiguration.fromEnvironment(["PEACH_LOCAL_MODEL_URL": "http://127.0.0.1:11434/v1/chat/completions", "PEACH_LOCAL_MODEL_NAME": "qwen3"])
        XCTAssertTrue(envCfg.makeRouter().local?.isAvailable() == true)

        let ckpt = repSession.encodeCheckpoint()
        let restored = PeachAgentSession(surface: surface, router: makeRouter { _ in "{}" })
        XCTAssertTrue(restored.restoreCheckpoint(ckpt, grant: nil)); XCTAssertEqual(restored.phase, AgentPhase.FINISHED)
        try Self.server.validateMessagesAgainstSchema([toolObs.rawJson, repObs.rawJson, occObs.rawJson])
    }

    func testStage3HardeningLocalCodecTablePreAndModelFailureRecovery() async throws {
        // 1. LocalHTTPModelAdapter must NEVER combine `response_format` with `tools` (llama-server HTTP 400)
        //    and must constrain local judge requests with a strict JSON schema.
        let actionReq = ModelRequest(
            observationId: "o-1", task: "Find price",
            messages: [ChatMessage(role: .USER, content: "Pick next action", cacheable: false)],
            actionSchemas: [ActionToolSchema(name: "peach_action", description: "Action", parametersJson: "{\"type\":\"object\"}")],
            isJudge: false, isRetry: false, pictureId: nil, maxOutputTokens: 256,
            structuredOutputJsonSchema: "{\"type\":\"object\",\"required\":[\"action\"],\"properties\":{\"action\":{\"type\":\"string\"}}}"
        )
        let actionBody = LocalHTTPModelAdapter.buildRequestBody(modelName: "qwen3vl-4b", request: actionReq)
        let actionObj = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(actionBody.utf8)) as? [String: Any])
        XCTAssertNotNil(actionObj["response_format"])
        XCTAssertNil(actionObj["tools"])

        let judgeReq = ModelRequest(
            observationId: "o-2", task: "Find price",
            messages: [ChatMessage(role: .USER, content: "Judge verdict", cacheable: false)],
            actionSchemas: [], isJudge: true, isRetry: false, pictureId: nil, maxOutputTokens: 256,
            structuredOutputJsonSchema: nil
        )
        let judgeBody = LocalHTTPModelAdapter.buildRequestBody(modelName: "qwen3vl-4b", request: judgeReq)
        let judgeObj = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(judgeBody.utf8)) as? [String: Any])
        XCTAssertNotNil(judgeObj["response_format"])
        XCTAssertNil(judgeObj["tools"])
        XCTAssertTrue(judgeBody.contains("key_points") && judgeBody.contains("failure_reason"))

        // 2. Extractor captures `<pre>` outputs (e.g. `/tools/` `#tool-output`) and combines leaf `<tr>`
        //    key/value cells (`Monthly price: $9/month`) so PageRead keyword filtering keeps prices paired.
        let surface = WKWebViewSurface(surfaceId: "s-harden"); defer { surface.closeOffscreenWindow() }
        try await surface.load(url: URL(string: "\(Self.server.origin)/tools/")!)
        let tObs0 = try await surface.observe(observationId: "o-pre-0", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertTrue(tObs0.message.text.contains { $0.text == "Ready" })
        let pSite = try decodeProposal("{\"type\":\"proposal\",\"id\":\"pt-pre\",\"observation\":\"o-pre-0\",\"action\":\"invoke_tool\",\"tool\":\"lookup_shipping_quote\",\"arguments\":{\"postal_code\":\"94107\"}}")
        _ = await surface.execute(proposal: pSite, observation: tObs0.message, presenceProofId: nil, maySend: false)
        let tObs1 = try await surface.observe(observationId: "o-pre-1", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertTrue(tObs1.message.text.contains { $0.text.contains("6.50") })

        try await surface.load(url: URL(string: "\(Self.server.origin)/replay/plans/solo")!)
        let soloObs = try await surface.observe(observationId: "o-tr-1", limit: 6000, includePicture: false, hostTools: [])
        XCTAssertTrue(soloObs.message.text.contains { $0.text == "Monthly price: $9/month" })
        try Self.server.validateMessagesAgainstSchema([tObs0.rawJson, tObs1.rawJson, soloObs.rawJson])

        // 3. ModelResult.Failure must cleanly fail & release the task so subsequent tasks never hit "busy".
        let unconsentedRouter = ModelRouter(
            policy: RoutingPolicy.RemoteOnly.shared, local: nil, remote: nil,
            consent: RemoteEgressConsent(granted: false, consentId: "", allowedOrigins: [], allowAccountPages: false)
        )
        let session = PeachAgentSession(surface: surface, router: unconsentedRouter)
        await session.startTask(text: "Read \(Self.server.origin)/replay/plans/solo", maxSteps: 4, maxMinutes: 2)
        XCTAssertEqual(session.finishedOutcome, "failed")
        XCTAssertTrue(session.finishedText?.contains("egress_not_authorized") == true)
        XCTAssertNil(session.activeTaskId)
        XCTAssertTrue(session.isTimerPaused)

        session.router = makeRouter { req in req.isJudge ? Self.judgePass : "{\"action\":\"finish\",\"text\":\"Solo Plan is $9/month.\"}" }
        await session.startTask(text: "Read \(Self.server.origin)/replay/plans/solo", maxSteps: 4, maxMinutes: 2)
        XCTAssertEqual(session.finishedOutcome, "done")
    }
}

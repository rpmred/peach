import AppKit
import Foundation
import PeachAgent
import WebKit

public enum SurfaceError: Error, LocalizedError {
    case extractorUnavailable, invalidObservation(String), navigationFailed(String), snapshotFailed
    public var errorDescription: String? {
        switch self {
        case .extractorUnavailable: "DOM extractor script missing."
        case .invalidObservation(let m): "Invalid observation: \(m)"
        case .navigationFailed(let m): "Navigation failed: \(m)"
        case .snapshotFailed: "Snapshot capture failed."
        }
    }
}

/// Native macOS `WKWebView` implementation of `BrowserSurface` (ADR-0001).
@MainActor
public final class WKWebViewSurface: NSObject, BrowserSurface, WKNavigationDelegate, WKUIDelegate, WKScriptMessageHandler {
    public let surfaceId: String
    public let webView: WKWebView

    private static var headlessLaunched = false
    private var offscreenWindow: NSWindow?
    private var navCont: CheckedContinuation<Void, Error>?
    private var navTimeoutTask: Task<Void, Never>?
    private var lastHttpStatus: Int?
    private var pendingDialogs: [DialogInfo] = []
    private var userActionHandler: ((UserActionMessage) -> Void)?
    private var actionInFlight = false, navigatedDuringAction = false, terminatedDuringAction = false
    private var postObsSeq = 0

    public var currentURL: URL? { webView.url }
    public var currentTitle: String { webView.title ?? "" }
    public var isLoading: Bool { webView.isLoading }
    public var canGoBack: Bool { webView.canGoBack }
    public var canGoForward: Bool { webView.canGoForward }
    public var estimatedProgress: Double { webView.estimatedProgress }

    public init(surfaceId: String = "s-1", websiteDataStore: WKWebsiteDataStore? = nil, attachOffscreenWindow: Bool = true, viewportSize: CGSize = CGSize(width: 1280, height: 800)) {
        self.surfaceId = surfaceId
        let cfg = WKWebViewConfiguration()
        cfg.websiteDataStore = websiteDataStore ?? .nonPersistent()
        let ucc = WKUserContentController()
        cfg.userContentController = ucc
        self.webView = WKWebView(frame: CGRect(origin: .zero, size: viewportSize), configuration: cfg)
        super.init()

        webView.navigationDelegate = self
        webView.uiDelegate = self
        ucc.add(self, contentWorld: .defaultClient, name: "peachUserAction")
        ucc.addUserScript(WKUserScript(source: Self.userActionJS, injectionTime: .atDocumentStart, forMainFrameOnly: true, in: .defaultClient))

        if attachOffscreenWindow {
            Self.ensureHeadlessAppLaunched()
            let win = NSWindow(contentRect: NSRect(x: -16000, y: -16000, width: viewportSize.width, height: viewportSize.height), styleMask: [.borderless], backing: .buffered, defer: false)
            win.isReleasedWhenClosed = false
            win.contentView = webView
            win.orderBack(nil)
            self.offscreenWindow = win
        }
    }

    public static func ensureHeadlessAppLaunched() {
        let app = NSApplication.shared
        if !headlessLaunched && app.activationPolicy() != .regular {
            headlessLaunched = true
            app.setActivationPolicy(.prohibited)
            app.finishLaunching()
        }
    }

    public func closeOffscreenWindow() { offscreenWindow?.close(); offscreenWindow = nil }
    public func setUserActionHandler(_ handler: ((UserActionMessage) -> Void)?) { userActionHandler = handler }

    private func finishNavigation(_ result: Result<Void, Error>) {
        navTimeoutTask?.cancel(); navTimeoutTask = nil
        guard let cont = navCont else { return }
        navCont = nil
        switch result {
        case .success: cont.resume()
        case .failure(let err): cont.resume(throwing: err)
        }
    }

    public func load(url: URL) async throws {
        pendingDialogs.removeAll(); lastHttpStatus = nil
        finishNavigation(.failure(CancellationError()))
        try await withCheckedThrowingContinuation { (c: CheckedContinuation<Void, Error>) in
            navCont = c
            navTimeoutTask = Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 15_000_000_000)
                self?.finishNavigation(.failure(SurfaceError.navigationFailed("Timed out loading \(url.absoluteString)")))
            }
            webView.load(URLRequest(url: url))
        }
        try? await Task.sleep(nanoseconds: 120_000_000)
    }

    public func goBack() async -> Bool {
        guard webView.canGoBack else { return false }
        let before = webView.url?.absoluteString; _ = webView.goBack()
        try? await Task.sleep(nanoseconds: 180_000_000); return webView.url?.absoluteString != before
    }

    public func goForward() async -> Bool {
        guard webView.canGoForward else { return false }
        let before = webView.url?.absoluteString; _ = webView.goForward()
        try? await Task.sleep(nanoseconds: 180_000_000); return webView.url?.absoluteString != before
    }

    public func reload() async { _ = webView.reload(); try? await Task.sleep(nanoseconds: 200_000_000) }
    public func stopLoading() { webView.stopLoading() }

    public func observe(observationId: String, limit: Int, includePicture: Bool, hostTools: [ToolSpec]) async throws -> SurfaceObservation {
        try await injectExtractor()
        guard let raw = try await webView.callAsyncJavaScript("return window.__peachHost.extract();", arguments: [:], in: nil, contentWorld: .defaultClient) as? [String: Any] else {
            throw SurfaceError.invalidObservation("Extractor returned non-dictionary.")
        }
        let urlStr = (raw["url"] as? String) ?? webView.url?.absoluteString ?? "about:blank"
        var barrier: [String: Any] = ["kind": (raw["barrierKind"] as? String) ?? "none"]
        if let st = lastHttpStatus {
            if st == 401 || st == 403 { barrier = ["kind": "denied", "status": st] }
            else if st == 404 || st == 410 { barrier = ["kind": "missing", "status": st] }
        }
        // Page-declared tools are ALWAYS forced to source="site"; only host-registered tools carry source="host".
        var tools: [[String: Any]] = hostTools.map { t in
            var d: [String: Any] = ["name": t.name, "description": t.description_, "source": "host"]
            if let s = t.submits { d["submits"] = s }; return d
        }
        let hostNames = Set(hostTools.map { $0.name })
        for st in (raw["siteTools"] as? [[String: Any]]) ?? [] {
            guard let name = st["name"] as? String, !name.isEmpty, !hostNames.contains(name) else { continue }
            let desc = (st["description"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? name
            var d: [String: Any] = ["name": String(name.prefix(128)), "description": String(desc.prefix(500)), "source": "site"]
            if let sub = st["submits"] as? String, ["yes", "no", "unsure"].contains(sub) { d["submits"] = sub }
            if let p = st["parameters"] as? [String: Any] { d["parameters"] = p }
            tools.append(d)
        }
        var obs: [String: Any] = [
            "type": "observation", "spec": 2, "id": observationId, "surface": surfaceId,
            "url": urlStr, "title": (raw["title"] as? String) ?? currentTitle,
            "load": webView.isLoading ? "loading" : "settled", "barrier": barrier,
            "text": (raw["text"] as? [[String: Any]]) ?? [], "elements": (raw["elements"] as? [[String: Any]]) ?? [],
            "complete": (raw["complete"] as? [String: Any]) ?? ["text": true, "elements": true, "frames": true],
        ]
        if let f = raw["frames"] as? [[String: Any]], !f.isEmpty { obs["frames"] = f }
        if !tools.isEmpty { obs["tools"] = Array(tools.prefix(50)) }
        if !pendingDialogs.isEmpty { obs["dialogs"] = pendingDialogs.prefix(10).map { ["kind": $0.kind, "text": $0.text] }; pendingDialogs.removeAll() }
        if includePicture && !((raw["hasSecrets"] as? Bool) ?? false),
           let vp = raw["viewport"] as? [String: Any], let w = vp["width"] as? Int, let h = vp["height"] as? Int, let boxes = raw["boxes"] as? [String: Any] {
            obs["picture"] = ["id": "img-\(observationId)", "width": max(1, w), "height": max(1, h)]
            obs["boxes"] = boxes
        }
        let data = try JSONSerialization.data(withJSONObject: obs, options: [.sortedKeys])
        guard let json = String(data: data, encoding: .utf8), let msg = ProtocolCodec.shared.decodeJson(raw: json) as? ObservationMessage else {
            throw SurfaceError.invalidObservation("ProtocolCodec decode failed.")
        }
        var links: [String: URL] = [:]
        for (k, v) in (raw["linkUrls"] as? [String: String]) ?? [:] { if let u = URL(string: v) { links[k] = u } }
        return SurfaceObservation(message: msg, rawJson: json, searchRefs: Set((raw["searchRefs"] as? [String]) ?? []), linkURLs: links)
    }

    public func execute(proposal: ProposalMessage, observation: ObservationMessage, presenceProofId: String?, maySend: Bool) async -> ReceiptMessage {
        actionInFlight = true; navigatedDuringAction = false; terminatedDuringAction = false
        defer { actionInFlight = false }
        switch proposal.action {
        case "navigate":
            guard let s = proposal.url, let u = URL(string: s) else { return receipt(proposal.id, "failed", "none", presence: presenceProofId) }
            do { try await load(url: u); return receipt(proposal.id, "applied", "navigated", obs: nextPostObs(), presence: presenceProofId) }
            catch { return receipt(proposal.id, "failed", "none", presence: presenceProofId) }
        case "back":
            let moved = await goBack()
            return receipt(proposal.id, "applied", moved ? "navigated" : "none", obs: nextPostObs(), presence: presenceProofId)
        case "wait":
            let ms = Int(proposal.waitFor?.content ?? "") ?? 250
            try? await Task.sleep(nanoseconds: UInt64(min(max(ms, 50), 2000)) * 1_000_000)
            return receipt(proposal.id, "applied", "none", obs: nextPostObs(), presence: presenceProofId)
        case "invoke_tool": return await executeTool(proposal, observation, presenceProofId)
        case "batch": return await executeBatch(proposal, observation, presenceProofId, maySend)
        default:
            var step: [String: Any] = ["action": proposal.action]
            if let v = proposal.ref { step["ref"] = v }; if let v = proposal.at { step["at"] = v.map { $0.doubleValue } }
            if let v = proposal.by { step["by"] = v }; if let v = proposal.text { step["text"] = v }
            if let v = proposal.clear { step["clear"] = v.boolValue }; if let v = proposal.option { step["option"] = v }
            if let v = proposal.key { step["key"] = v }; if let v = proposal.modifiers { step["modifiers"] = v }
            let r = await runDOMStep(step, ref: proposal.ref, action: proposal.action, obs: observation, maySend: maySend)
            return receipt(proposal.id, r.0, r.1, obs: nextPostObs(), matches: r.2, presence: presenceProofId, output: r.3)
        }
    }

    public func fetchPublicGet(url: URL, getId: String, limit: Int) async -> GetResultMessage {
        let eph = WKWebViewSurface(surfaceId: "get-\(getId)", websiteDataStore: .nonPersistent(), attachOffscreenWindow: true)
        defer { eph.closeOffscreenWindow() }
        do {
            try await eph.load(url: url)
            let status = eph.lastHttpStatus ?? 200
            let obs = try await eph.observe(observationId: "go-\(getId)", limit: limit, includePicture: false, hostTools: [])
            let text = String(obs.message.text.map { $0.text }.joined(separator: "\n").prefix(limit))
            let outcome = ["denied", "login", "captcha", "challenge"].contains(obs.message.barrier.kind) ? obs.message.barrier.kind : (status >= 400 ? "failed" : "usable")
            return GetResultMessage(id: getId, url: obs.message.url, outcome: outcome, observation: obs.message.id, transport: GetTransport(status: KotlinInt(int: Int32(status))), adjustments: [], title: obs.message.title, text: text, type: "get_result")
        } catch {
            return GetResultMessage(id: getId, url: url.absoluteString, outcome: "failed", observation: nil, transport: nil, adjustments: [], title: nil, text: nil, type: "get_result")
        }
    }

    public func captureSnapshotPNG() async throws -> Data {
        let img = try await webView.takeSnapshot(configuration: WKSnapshotConfiguration())
        guard let tiff = img.tiffRepresentation, let rep = NSBitmapImageRep(data: tiff), let png = rep.representation(using: .png, properties: [:]) else { throw SurfaceError.snapshotFailed }
        return png
    }

    private func executeTool(_ p: ProposalMessage, _ obs: ObservationMessage, _ presence: String?) async -> ReceiptMessage {
        guard let name = p.tool, let spec = obs.findTool(name: name) else { return receipt(p.id, "failed", "none", presence: presence) }
        if spec.source == "host" && name == PeachHostTools.readPageSummaryName {
            return receipt(p.id, "applied", "none", obs: obs.id, presence: presence, output: PeachHostTools.executeReadPageSummary(observation: obs))
        }
        var args: [String: Any] = [:]
        for (k, v) in p.arguments ?? [:] { args[k] = (v as? Kotlinx_serialization_jsonJsonPrimitive)?.content ?? String(describing: v) }
        do {
            let out = try await webView.callAsyncJavaScript("if (typeof window.peachInvokeSiteTool !== 'function') return null; return JSON.stringify(await window.peachInvokeSiteTool(n, a));", arguments: ["n": name, "a": args], in: nil, contentWorld: .page) as? String
            guard let out else { return receipt(p.id, "failed", "none", presence: presence) }
            return receipt(p.id, "applied", "changed", obs: nextPostObs(), presence: presence, output: String(out.prefix(8000)))
        } catch { return receipt(p.id, "outcome_unknown", "none", presence: presence) }
    }

    private func executeBatch(_ p: ProposalMessage, _ obs: ObservationMessage, _ presence: String?, _ maySend: Bool) async -> ReceiptMessage {
        guard let steps = p.steps, !steps.isEmpty else { return receipt(p.id, "failed", "none", presence: presence) }
        var stepRecs: [StepReceipt] = []; var overallRes = "applied"; var overallEff = "none"
        for (i, st) in steps.enumerated() {
            var d: [String: Any] = ["action": st.action]
            if let v = st.ref { d["ref"] = v }; if let v = st.at { d["at"] = v.map { $0.doubleValue } }; if let v = st.text { d["text"] = v }; if let v = st.clear { d["clear"] = v.boolValue }
            if let v = st.option { d["option"] = v }; if let v = st.key { d["key"] = v }; if let v = st.modifiers { d["modifiers"] = v }
            let r = await runDOMStep(d, ref: st.ref, action: st.action, obs: obs, maySend: maySend)
            stepRecs.append(StepReceipt(index: Int32(i), result: r.0, effect: r.1, matches: r.2.map { KotlinBoolean(bool: $0) }))
            if r.1 == "navigated" { overallEff = "navigated" } else if r.1 == "changed" && overallEff == "none" { overallEff = "changed" }
            if r.0 != "applied" { overallRes = r.0; break }
        }
        return ReceiptMessage(proposal: p.id, result: overallRes, effect: overallEff, observation: nextPostObs(), matches: nil, presence: presence, adjustments: nil, newSurface: nil, output: nil, steps: stepRecs, type: "receipt")
    }

    private func runDOMStep(_ step: [String: Any], ref: String?, action: String, obs: ObservationMessage, maySend: Bool) async -> (String, String, Bool?, String?) {
        do {
            try await injectExtractor()
            let beforeURL = webView.url?.absoluteString
            let raw = try await webView.callAsyncJavaScript("return window.__peachHost.performStep(s);", arguments: ["s": step], in: nil, contentWorld: .defaultClient) as? [String: Any]
            try? await Task.sleep(nanoseconds: 140_000_000)
            var waited = 0
            while webView.isLoading && waited < 25 { try? await Task.sleep(nanoseconds: 100_000_000); waited += 1 }
            if navigatedDuringAction { try? await Task.sleep(nanoseconds: 100_000_000) }
            if terminatedDuringAction { return ("outcome_unknown", "none", nil, nil) }
            guard let raw else { return ("failed", "none", nil, nil) }
            var res = (raw["result"] as? String) ?? "failed", eff = (raw["effect"] as? String) ?? "none"
            if navigatedDuringAction || webView.url?.absoluteString != beforeURL { eff = "navigated"; res = "applied" }
            let sub = ref.flatMap { obs.findElement(ref: $0)?.submits }
            if res == "applied" && eff == "none" && pendingDialogs.isEmpty && (sub == "yes" || (sub == "unsure" && maySend && action == "click")) { res = "outcome_unknown" }
            return (res, eff, raw["matches"] as? Bool, raw["output"] as? String)
        } catch {
            return (navigatedDuringAction ? "applied" : "outcome_unknown", navigatedDuringAction ? "navigated" : "none", nil, nil)
        }
    }

    private func nextPostObs() -> String { postObsSeq += 1; return "o-post-\(postObsSeq)" }
    private func receipt(_ pid: String, _ res: String, _ eff: String, obs: String? = nil, matches: Bool? = nil, presence: String? = nil, output: String? = nil) -> ReceiptMessage {
        ReceiptMessage(proposal: pid, result: res, effect: eff, observation: obs, matches: matches.map { KotlinBoolean(bool: $0) }, presence: presence, adjustments: nil, newSurface: nil, output: output, steps: nil, type: "receipt")
    }
    private func injectExtractor() async throws {
        guard let u = Bundle.module.url(forResource: "extractor", withExtension: "js"), let src = try? String(contentsOf: u, encoding: .utf8) else { throw SurfaceError.extractorUnavailable }
        _ = try await webView.callAsyncJavaScript(src, arguments: [:], in: nil, contentWorld: .defaultClient)
    }

    public func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) { if actionInFlight { navigatedDuringAction = true } }
    public func webView(_ webView: WKWebView, decidePolicyFor navigationResponse: WKNavigationResponse, decisionHandler: @escaping (WKNavigationResponsePolicy) -> Void) {
        if let http = navigationResponse.response as? HTTPURLResponse, navigationResponse.isForMainFrame { lastHttpStatus = http.statusCode }
        decisionHandler(.allow)
    }
    public func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) { finishNavigation(.success(())) }
    public func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) { finishNavigation(.failure(SurfaceError.navigationFailed(error.localizedDescription))) }
    public func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) { finishNavigation(.failure(SurfaceError.navigationFailed(error.localizedDescription))) }
    public func webViewWebContentProcessDidTerminate(_ webView: WKWebView) {
        if actionInFlight { terminatedDuringAction = true }
        finishNavigation(.failure(SurfaceError.navigationFailed("Web content process terminated")))
    }
    public func webView(_ webView: WKWebView, runJavaScriptAlertPanelWithMessage msg: String, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping () -> Void) { pendingDialogs.append(DialogInfo(kind: "alert", text: String(msg.prefix(500)))); completionHandler() }
    public func webView(_ webView: WKWebView, runJavaScriptConfirmPanelWithMessage msg: String, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping (Bool) -> Void) { pendingDialogs.append(DialogInfo(kind: "confirm", text: String(msg.prefix(500)))); completionHandler(false) }
    public func webView(_ webView: WKWebView, runJavaScriptTextInputPanelWithPrompt prompt: String, defaultText: String?, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping (String?) -> Void) { pendingDialogs.append(DialogInfo(kind: "prompt", text: String(prompt.prefix(500)))); completionHandler(nil) }
    public func userContentController(_ userContentController: WKUserContentController, didReceive message: WKScriptMessage) {
        guard message.name == "peachUserAction", let b = message.body as? [String: Any] else { return }
        userActionHandler?(UserActionMessage(surface: surfaceId, action: (b["action"] as? String) ?? "click", role: b["role"] as? String, name: b["name"] as? String, group: nil, submitted: (b["submitted"] as? Bool).map { KotlinBoolean(bool: $0) }, type: "user_action"))
    }
    private static let userActionJS = """
    (() => { document.addEventListener('click', (e) => {
      if (!e.isTrusted) return;
      const el = e.target?.closest?.('button,a,input,select'); if (!el) return;
      const sub = el.tagName === 'BUTTON' && (!el.type || el.type === 'submit') && !!el.form;
      window.webkit?.messageHandlers?.peachUserAction?.postMessage({ action: sub ? 'submit' : 'click', role: el.tagName.toLowerCase(), name: (el.innerText || el.getAttribute('aria-label') || '').trim().slice(0, 120), submitted: sub });
    }, true); })();
    """
}

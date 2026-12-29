import Foundation
import LocalAuthentication
import PeachAgent
import PeachBrowserCore
import WebKit

/// Biometric/device-lock presence verifier backing `Confirm Presence` on `needs_presence` gates.
@MainActor
public protocol PresenceAuthenticator {
    func authenticate(reason: String) async -> String?
}

@MainActor
public struct BiometricPresenceAuthenticator: PresenceAuthenticator {
    public init() {}
    public func authenticate(reason: String) async -> String? {
        let ctx = LAContext()
        var err: NSError?
        guard ctx.canEvaluatePolicy(.deviceOwnerAuthentication, error: &err) else { return nil }
        do {
            let ok = try await ctx.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: reason)
            return ok ? "pr-lac-\(UUID().uuidString.prefix(8))" : nil
        } catch { return nil }
    }
}

/// Real per-tab browser state backed directly by a `WKWebViewSurface` and `PeachAgentSession`.
@MainActor
public final class BrowserTabState: Identifiable, ObservableObject {
    public let id: String
    public let surface: WKWebViewSurface
    public let session: PeachAgentSession

    @Published public private(set) var title: String = "New Tab"
    @Published public private(set) var urlString: String = ""
    @Published public private(set) var isLoading: Bool = false
    @Published public private(set) var canGoBack: Bool = false
    @Published public private(set) var canGoForward: Bool = false
    @Published public private(set) var estimatedProgress: Double = 0
    @Published public private(set) var sessionVersion: Int = 0

    private var kvoTokens: [NSKeyValueObservation] = []

    public init(id: String, surface: WKWebViewSurface, router: ModelRouter) {
        self.id = id
        self.surface = surface
        self.session = PeachAgentSession(surface: surface, router: router)
        self.session.setChangeHandler { [weak self] in
            self?.sessionVersion &+= 1
            self?.objectWillChange.send()
        }
        let wv = surface.webView
        kvoTokens = [
            wv.observe(\.title, options: [.initial, .new]) { [weak self] w, _ in
                Task { @MainActor in self?.syncMetadata(w) }
            },
            wv.observe(\.url, options: [.initial, .new]) { [weak self] w, _ in
                Task { @MainActor in self?.syncMetadata(w) }
            },
            wv.observe(\.isLoading, options: [.initial, .new]) { [weak self] w, _ in
                Task { @MainActor in self?.isLoading = w.isLoading }
            },
            wv.observe(\.canGoBack, options: [.initial, .new]) { [weak self] w, _ in
                Task { @MainActor in self?.canGoBack = w.canGoBack }
            },
            wv.observe(\.canGoForward, options: [.initial, .new]) { [weak self] w, _ in
                Task { @MainActor in self?.canGoForward = w.canGoForward }
            },
            wv.observe(\.estimatedProgress, options: [.initial, .new]) { [weak self] w, _ in
                Task { @MainActor in self?.estimatedProgress = w.estimatedProgress }
            },
        ]
    }

    private func syncMetadata(_ wv: WKWebView) {
        urlString = wv.url?.absoluteString ?? ""
        if let t = wv.title, !t.isEmpty { title = t }
        else if let host = wv.url?.host, !host.isEmpty { title = host }
        else { title = "New Tab" }
    }
}

/// Workspace state for the macOS SwiftUI daily-driver browser and collapsible Peach Agent Rail.
@MainActor
public final class BrowserWorkspaceController: ObservableObject {
    @Published public private(set) var tabs: [BrowserTabState] = []
    @Published public var activeTabId: String = ""
    @Published public var isRailVisible: Bool = false
    @Published public var addressDraft: String = ""
    @Published public var taskDraft: String = ""
    @Published public var questionReplyDraft: String = ""
    @Published public var modelConfig: PeachModelConfiguration

    public var presenceAuthenticator: PresenceAuthenticator
    public var controlFrames: [String: CGRect] = [:]
    private let websiteDataStore: WKWebsiteDataStore
    private let makeRouterForTab: (PeachModelConfiguration) -> ModelRouter
    private var tabSeq = 0

    public var activeTab: BrowserTabState {
        tabs.first { $0.id == activeTabId } ?? tabs[0]
    }

    public init(
        modelConfig: PeachModelConfiguration = .fromEnvironment(),
        presenceAuthenticator: PresenceAuthenticator? = nil,
        websiteDataStore: WKWebsiteDataStore? = nil,
        routerFactory: ((PeachModelConfiguration) -> ModelRouter)? = nil,
        initialURL: URL? = nil
    ) {
        self.modelConfig = modelConfig
        self.presenceAuthenticator = presenceAuthenticator ?? BiometricPresenceAuthenticator()
        self.websiteDataStore = websiteDataStore ?? .default()
        self.makeRouterForTab = routerFactory ?? { $0.makeRouter() }
        let first = createTab()
        tabs = [first]
        activeTabId = first.id
        if let initialURL {
            addressDraft = initialURL.absoluteString
            Task { try? await first.surface.load(url: initialURL); self.syncAddressBar() }
        }
    }

    private func createTab() -> BrowserTabState {
        tabSeq += 1
        let sid = "s-\(tabSeq)"
        let surf = WKWebViewSurface(surfaceId: sid, websiteDataStore: websiteDataStore, attachOffscreenWindow: false)
        return BrowserTabState(id: sid, surface: surf, router: makeRouterForTab(modelConfig))
    }

    @discardableResult
    public func newTab(url: URL? = nil) -> BrowserTabState {
        let tab = createTab()
        tabs.append(tab)
        activeTabId = tab.id
        addressDraft = url?.absoluteString ?? ""
        if let url { Task { try? await tab.surface.load(url: url); self.syncAddressBar() } }
        return tab
    }

    public func selectTab(_ id: String) {
        guard tabs.contains(where: { $0.id == id }) else { return }
        activeTabId = id
        syncAddressBar()
    }

    public func closeTab(_ id: String) {
        guard let idx = tabs.firstIndex(where: { $0.id == id }) else { return }
        tabs.remove(at: idx)
        if tabs.isEmpty {
            let fresh = createTab()
            tabs = [fresh]
            activeTabId = fresh.id
        } else if activeTabId == id {
            activeTabId = tabs[min(idx, tabs.count - 1)].id
        }
        syncAddressBar()
    }

    public func syncAddressBar() {
        addressDraft = activeTab.surface.currentURL?.absoluteString ?? activeTab.urlString
    }

    public func navigateToAddressDraft() async {
        guard let url = Self.normalizeURL(addressDraft) else { return }
        addressDraft = url.absoluteString
        try? await activeTab.surface.load(url: url)
        syncAddressBar()
    }

    public func goBack() async { _ = await activeTab.surface.goBack(); syncAddressBar() }
    public func goForward() async { _ = await activeTab.surface.goForward(); syncAddressBar() }
    public func reloadOrStop() async {
        if activeTab.isLoading { activeTab.surface.stopLoading() }
        else { await activeTab.surface.reload() }
        syncAddressBar()
    }
    public func toggleRail() { isRailVisible.toggle() }

    public func applyModelConfiguration(_ config: PeachModelConfiguration) {
        modelConfig = config
        let newRouter = makeRouterForTab(config)
        for tab in tabs { tab.session.router = newRouter }
    }

    public func runTask(maxSteps: Int = 12, maxMinutes: Double = 5.0, grant: GrantMessage? = nil) async {
        let prompt = taskDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !prompt.isEmpty else { return }
        isRailVisible = true
        await activeTab.session.startTask(text: prompt, maxSteps: maxSteps, maxMinutes: maxMinutes, grant: grant)
        syncAddressBar()
    }

    public func stopTask() async { await activeTab.session.stopTask() }
    public func toggleTakeOver() async {
        if activeTab.session.userHasControl { await activeTab.session.resumeFromTakeOver() }
        else { await activeTab.session.takeOver() }
        syncAddressBar()
    }
    public func approveGate() async { await activeTab.session.approvePendingGate(); syncAddressBar() }
    public func denyGate() async { await activeTab.session.denyPendingGate() }
    public func confirmPresenceGate() async {
        guard let gate = activeTab.session.pendingGate, gate.kind == "presence" else { return }
        if let proof = await presenceAuthenticator.authenticate(reason: "\(gate.actionSummary): \(gate.reason)") {
            await activeTab.session.confirmPendingPresence(proofId: proof)
            syncAddressBar()
        } else {
            await activeTab.session.denyPendingGate()
        }
    }
    public func replyYes() async { await activeTab.session.replyToQuestion(answer: "yes"); syncAddressBar() }
    public func replyNo() async { await activeTab.session.replyToQuestion(answer: "no"); syncAddressBar() }
    public func replyText() async {
        let txt = questionReplyDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !txt.isEmpty else { return }
        questionReplyDraft = ""
        await activeTab.session.replyToQuestion(answer: "text", text: txt)
        syncAddressBar()
    }

    public static func normalizeURL(_ raw: String) -> URL? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }
        if trimmed.hasPrefix("http://") || trimmed.hasPrefix("https://") { return URL(string: trimmed) }
        let scheme = (trimmed.hasPrefix("127.0.0.1") || trimmed.hasPrefix("localhost")) ? "http://" : "https://"
        return URL(string: scheme + trimmed)
    }
}

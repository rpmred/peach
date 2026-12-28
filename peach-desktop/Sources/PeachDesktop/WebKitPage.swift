import AppKit
import WebKit

/// One page in Apple's own engine, with the same few methods that `chrome.js` gives the host:
/// open, run, press, earlier, back and close. The host, `page.js` and the agent stay as they are.
///
/// Nothing here needs a debugger. The page reader runs in a world of its own that the page's
/// scripts cannot reach, a press is a real mouse event given to the view, and the page starts
/// signed out because it has a data store of its own that is never written to disk.
@MainActor
public final class WebKitPage: NSObject, WKNavigationDelegate {
    public struct Response: Equatable {
        public var status = 0
        public var challenge = false
    }

    public private(set) var response = Response()
    public let view: WKWebView
    public let window: NSWindow
    private let world = WKContentWorld.world(name: "reader")
    private var loading: CheckedContinuation<String?, Never>?

    /// `reader` is the text of `page.js`, the same file every engine uses.
    public init(reader: String, size: NSSize = NSSize(width: 1280, height: 800)) {
        let configuration = WKWebViewConfiguration()
        configuration.websiteDataStore = .nonPersistent()
        let functions = reader.replacingOccurrences(of: "export function", with: "function")
        configuration.userContentController.addUserScript(
            WKUserScript(source: functions, injectionTime: .atDocumentStart, forMainFrameOnly: true, in: world)
        )
        let frame = NSRect(origin: .zero, size: size)
        view = WKWebView(frame: frame, configuration: configuration)
        window = NSWindow(contentRect: frame, styleMask: [.titled, .closable, .resizable], backing: .buffered, defer: false)
        super.init()
        window.isReleasedWhenClosed = false
        window.contentView = view
        view.navigationDelegate = self
        // On screen, behind whatever the person is doing.
        window.orderBack(nil)
    }

    /// Load an address. Returns what went wrong, or nil when the page has loaded.
    public func open(_ url: URL) async -> String? {
        await withCheckedContinuation { continuation in
            loading = continuation
            view.load(URLRequest(url: url))
        }
    }

    /// Run one function of `page.js` in the reader's world and return what it returns.
    public func run(_ function: String, _ arguments: [Any] = []) async throws -> Any? {
        let list = String(decoding: try JSONSerialization.data(withJSONObject: arguments), as: UTF8.self)
        return try await view.callAsyncJavaScript("return \(function)(...\(list))", arguments: [:], in: nil, contentWorld: world)
    }

    /// A real press and release of the mouse at a point in the page, counted from its top left.
    public func press(x: Double, y: Double) {
        let inView = NSPoint(x: x, y: view.isFlipped ? y : Double(view.bounds.height) - y)
        let inWindow = view.convert(inView, to: nil)
        func event(_ type: NSEvent.EventType, clicks: Int) -> NSEvent? {
            NSEvent.mouseEvent(
                with: type, location: inWindow, modifierFlags: [], timestamp: ProcessInfo.processInfo.systemUptime,
                windowNumber: window.windowNumber, context: nil, eventNumber: 0, clickCount: clicks,
                pressure: type == .leftMouseDown ? 1 : 0
            )
        }
        if let moved = event(.mouseMoved, clicks: 0) { view.mouseMoved(with: moved) }
        if let down = event(.leftMouseDown, clicks: 1) { view.mouseDown(with: down) }
        if let up = event(.leftMouseUp, clicks: 1) { view.mouseUp(with: up) }
    }

    /// Whether there is a page before this one in the history.
    public var earlier: Bool { view.canGoBack }

    public func back() { view.goBack() }

    /// Let go of the page and close its window.
    public func close() {
        view.navigationDelegate = nil
        window.close()
    }

    private func loaded(_ problem: String?) {
        loading?.resume(returning: problem)
        loading = nil
    }

    public func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        loaded(nil)
    }

    public func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
        loaded(error.localizedDescription)
    }

    public func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        loaded(error.localizedDescription)
    }

    public func webView(_ webView: WKWebView, decidePolicyFor navigationResponse: WKNavigationResponse) async -> WKNavigationResponsePolicy {
        if navigationResponse.isForMainFrame, let http = navigationResponse.response as? HTTPURLResponse {
            response = Response(status: http.statusCode, challenge: http.value(forHTTPHeaderField: "cf-mitigated") == "challenge")
        }
        return .allow
    }
}

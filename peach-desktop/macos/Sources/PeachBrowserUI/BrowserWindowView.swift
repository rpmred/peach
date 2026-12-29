import AppKit
import PeachBrowserCore
import SwiftUI
import WebKit

struct ControlFramesKey: PreferenceKey {
    static var defaultValue: [String: CGRect] = [:]
    static func reduce(value: inout [String: CGRect], nextValue: () -> [String: CGRect]) {
        value.merge(nextValue()) { _, rhs in rhs }
    }
}

extension View {
    func trackControlFrame(_ id: String) -> some View {
        background(GeometryReader { g in
            Color.clear.preference(key: ControlFramesKey.self, value: [id: g.frame(in: .named("peach-browser-window"))])
        })
    }
}

/// Hosts the active tab's live `WKWebView` inside SwiftUI without custom rendering layers.
public struct WebViewContainer: NSViewRepresentable {
    public let webView: WKWebView

    public func makeNSView(context: Context) -> NSView {
        let container = NSView(frame: .zero)
        attach(webView, to: container)
        return container
    }

    public func updateNSView(_ nsView: NSView, context: Context) {
        if nsView.subviews.first !== webView {
            nsView.subviews.forEach { $0.removeFromSuperview() }
            attach(webView, to: nsView)
        }
    }

    private func attach(_ view: WKWebView, to container: NSView) {
        view.removeFromSuperview()
        view.translatesAutoresizingMaskIntoConstraints = false
        container.addSubview(view)
        NSLayoutConstraint.activate([
            view.leadingAnchor.constraint(equalTo: container.leadingAnchor),
            view.trailingAnchor.constraint(equalTo: container.trailingAnchor),
            view.topAnchor.constraint(equalTo: container.topAnchor),
            view.bottomAnchor.constraint(equalTo: container.bottomAnchor),
        ])
    }
}

/// Standard SwiftUI macOS daily-driver browser window with dominant >= 70% WKWebView viewport.
public struct BrowserWindowView: View {
    @ObservedObject public var controller: BrowserWorkspaceController

    public init(controller: BrowserWorkspaceController) {
        self.controller = controller
    }

    public var body: some View {
        BrowserTabBoundView(controller: controller, tab: controller.activeTab)
            .frame(minWidth: 900, minHeight: 600)
            .coordinateSpace(name: "peach-browser-window")
            .onPreferenceChange(ControlFramesKey.self) { controller.controlFrames = $0 }
    }
}

private struct BrowserTabBoundView: View {
    @ObservedObject var controller: BrowserWorkspaceController
    @ObservedObject var tab: BrowserTabState

    var body: some View {
        GeometryReader { geo in
            let railWidth = min(272.0, floor(geo.size.width * 0.22))
            VStack(spacing: 0) {
                tabStrip
                Divider()
                navigationBar
                if tab.isLoading {
                    ProgressView(value: tab.estimatedProgress)
                        .progressViewStyle(.linear)
                        .controlSize(.mini)
                }
                Divider()
                HStack(spacing: 0) {
                    WebViewContainer(webView: tab.surface.webView)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    if controller.isRailVisible {
                        Divider()
                        AgentRailView(controller: controller, tab: tab)
                            .frame(width: railWidth)
                            .frame(maxHeight: .infinity)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .onChange(of: tab.urlString) { _, newURL in
            if !newURL.isEmpty { controller.addressDraft = newURL }
        }
    }

    private var tabStrip: some View {
        HStack(spacing: 4) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 4) {
                    ForEach(controller.tabs) { item in
                        TabItemRow(
                            tab: item,
                            isSelected: item.id == controller.activeTabId,
                            onSelect: { controller.selectTab(item.id) },
                            onClose: { controller.closeTab(item.id) }
                        )
                    }
                }
                .padding(.horizontal, 6)
            }
            Button { controller.newTab() } label: { Image(systemName: "plus") }
                .buttonStyle(.borderless)
                .accessibilityIdentifier("new-tab-button")
                .accessibilityLabel("New Tab")
                .help("New Tab")
                .trackControlFrame("new-tab-button")
                .padding(.trailing, 8)
        }
        .frame(height: 28)
        .background(Color(nsColor: .windowBackgroundColor))
    }

    private var navigationBar: some View {
        HStack(spacing: 8) {
            Button { Task { await controller.goBack() } } label: { Image(systemName: "chevron.left") }
                .buttonStyle(.borderless)
                .disabled(!tab.canGoBack)
                .accessibilityIdentifier("nav-back")
                .accessibilityLabel("Back")
                .trackControlFrame("nav-back")

            Button { Task { await controller.goForward() } } label: { Image(systemName: "chevron.right") }
                .buttonStyle(.borderless)
                .disabled(!tab.canGoForward)
                .accessibilityIdentifier("nav-forward")
                .accessibilityLabel("Forward")
                .trackControlFrame("nav-forward")

            Button { Task { await controller.reloadOrStop() } } label: { Image(systemName: tab.isLoading ? "xmark" : "arrow.clockwise") }
                .buttonStyle(.borderless)
                .accessibilityIdentifier("nav-reload")
                .accessibilityLabel(tab.isLoading ? "Stop Loading" : "Reload")
                .trackControlFrame("nav-reload")

            TextField("Search or enter website address", text: $controller.addressDraft)
                .textFieldStyle(.roundedBorder)
                .accessibilityIdentifier("address-bar")
                .onSubmit { Task { await controller.navigateToAddressDraft() } }

            Button { controller.toggleRail() } label: { Image(systemName: "sidebar.right") }
                .buttonStyle(.borderless)
                .accessibilityIdentifier("toggle-agent-rail")
                .accessibilityLabel("Toggle Peach Agent")
                .help("Toggle Peach Agent")
                .trackControlFrame("toggle-agent-rail")
        }
        .padding(.horizontal, 10)
        .frame(height: 34)
        .background(Color(nsColor: .controlBackgroundColor))
    }
}

private struct TabItemRow: View {
    @ObservedObject var tab: BrowserTabState
    let isSelected: Bool
    let onSelect: () -> Void
    let onClose: () -> Void

    var body: some View {
        HStack(spacing: 6) {
            Button(action: onSelect) {
                Text(tab.title)
                    .font(.caption)
                    .lineLimit(1)
                    .frame(maxWidth: 160, alignment: .leading)
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("select-tab-\(tab.id)")
            .trackControlFrame("select-tab-\(tab.id)")

            Button(action: onClose) {
                Image(systemName: "xmark").font(.caption2)
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("close-tab-\(tab.id)")
            .accessibilityLabel("Close \(tab.title)")
            .trackControlFrame("close-tab-\(tab.id)")
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
        .background(isSelected ? Color(nsColor: .controlBackgroundColor) : Color.clear)
    }
}

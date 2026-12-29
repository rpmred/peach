import AppKit
import PeachBrowserCore
import SwiftUI
import WebKit

public struct ViewportLayoutMetrics: Equatable {
    public let windowSize: CGSize
    public let webViewFrame: CGRect
    public let areaRatio: Double
}

/// Non-intrusive offscreen `NSWindow` host for SwiftUI layout assertions, real NSEvent tap-through tests,
/// and composited full-window macOS screenshots (never steals focus or pops over the user's desktop).
@MainActor
public final class OffscreenBrowserWindow {
    public let controller: BrowserWorkspaceController
    public let window: NSWindow
    public let hostingView: NSHostingView<BrowserWindowView>
    private var eventSeq = 1

    public init(controller: BrowserWorkspaceController, size: CGSize = CGSize(width: 1280, height: 800)) {
        self.controller = controller
        WKWebViewSurface.ensureHeadlessAppLaunched()
        self.hostingView = NSHostingView(rootView: BrowserWindowView(controller: controller))
        self.hostingView.frame = NSRect(origin: .zero, size: size)
        let win = NSWindow(
            contentRect: NSRect(x: -16000, y: -16000, width: size.width, height: size.height),
            styleMask: [.titled, .closable, .resizable],
            backing: .buffered,
            defer: false
        )
        win.title = "Peach Browser"
        win.isReleasedWhenClosed = false
        win.contentView = hostingView
        win.orderBack(nil)
        self.window = win
        pumpLayoutSync()
    }

    public func close() { window.close() }

    public func pumpLayoutSync() {
        hostingView.needsLayout = true
        hostingView.layoutSubtreeIfNeeded()
        window.layoutIfNeeded()
        if let rep = hostingView.bitmapImageRepForCachingDisplay(in: hostingView.bounds) {
            hostingView.cacheDisplay(in: hostingView.bounds, to: rep)
        }
    }

    public func pumpLayout() async {
        pumpLayoutSync()
        try? await Task.sleep(nanoseconds: 60_000_000)
        pumpLayoutSync()
    }

    public func measureViewport() async -> ViewportLayoutMetrics? {
        await pumpLayout()
        guard let wv = findSubview(ofType: WKWebView.self, in: hostingView) else { return nil }
        let frame = wv.convert(wv.bounds, to: hostingView)
        let ws = hostingView.bounds.size
        let total = max(1.0, Double(ws.width * ws.height))
        return ViewportLayoutMetrics(windowSize: ws, webViewFrame: frame, areaRatio: Double(frame.width * frame.height) / total)
    }

    public func allButtonTitles() -> [String] {
        var titles: [String] = []
        collectButtons(in: hostingView, into: &titles)
        return titles
    }

    /// Sends real AppKit `.leftMouseDown` + `.leftMouseUp` events to a rendered SwiftUI control's center pixel.
    @discardableResult
    public func clickControl(_ identifier: String) async -> Bool {
        await pumpLayout()
        guard let rect = controller.controlFrames[identifier], rect.width > 0, rect.height > 0 else { return false }
        let pt = NSPoint(x: rect.midX, y: hostingView.isFlipped ? rect.midY : (hostingView.bounds.height - rect.midY))
        let winPt = hostingView.convert(pt, to: nil)
        let now = ProcessInfo.processInfo.systemUptime
        eventSeq += 2
        guard let down = NSEvent.mouseEvent(with: .leftMouseDown, location: winPt, modifierFlags: [], timestamp: now, windowNumber: window.windowNumber, context: nil, eventNumber: eventSeq - 1, clickCount: 1, pressure: 1.0),
              let up = NSEvent.mouseEvent(with: .leftMouseUp, location: winPt, modifierFlags: [], timestamp: now + 0.01, windowNumber: window.windowNumber, context: nil, eventNumber: eventSeq, clickCount: 1, pressure: 0.0) else {
            return false
        }
        if let hitBtn = hostingView.hitTest(pt) as? NSButton, hitBtn.isEnabled {
            hitBtn.performClick(nil)
        } else {
            // Queue leftMouseUp before sending leftMouseDown so any modal NSCell.trackMouse /
            // NSWindow.trackEvents loop immediately dequeues it instead of hanging on macOS 26.
            NSApp.postEvent(up, atStart: true)
            window.sendEvent(down)
            if let leftover = NSApp.nextEvent(matching: .leftMouseUp, until: .distantPast, inMode: .default, dequeue: true) {
                window.sendEvent(leftover)
            }
        }
        await pumpLayout()
        return true
    }

    /// Renders full SwiftUI chrome + composited live `WKWebView` pixels to PNG without stealing focus.
    public func captureFullWindowPNG() async throws -> Data {
        await pumpLayout()
        let bounds = hostingView.bounds
        let scale: CGFloat = 2.0
        guard let rep = NSBitmapImageRep(
            bitmapDataPlanes: nil, pixelsWide: max(1, Int(bounds.width * scale)), pixelsHigh: max(1, Int(bounds.height * scale)),
            bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0
        ) else { throw NSError(domain: "OffscreenBrowserWindow", code: 1) }
        rep.size = bounds.size
        hostingView.cacheDisplay(in: bounds, to: rep)

        if let wv = findSubview(ofType: WKWebView.self, in: hostingView),
           let webImg = try? await wv.takeSnapshot(configuration: WKSnapshotConfiguration()) {
            let rect = wv.convert(wv.bounds, to: hostingView)
            // NSGraphicsContext(bitmapImageRep:) is bottom-left origin while NSHostingView is top-left flipped.
            let drawRect = hostingView.isFlipped
                ? NSRect(x: rect.origin.x, y: bounds.height - rect.origin.y - rect.height, width: rect.width, height: rect.height)
                : rect
            NSGraphicsContext.saveGraphicsState()
            if let ctx = NSGraphicsContext(bitmapImageRep: rep) {
                NSGraphicsContext.current = ctx
                webImg.draw(in: drawRect, from: .zero, operation: .sourceOver, fraction: 1.0)
            }
            NSGraphicsContext.restoreGraphicsState()
        }
        guard let png = rep.representation(using: .png, properties: [:]) else {
            throw NSError(domain: "OffscreenBrowserWindow", code: 2)
        }
        return png
    }

    private func findSubview<T: NSView>(ofType type: T.Type, in view: NSView) -> T? {
        if let match = view as? T { return match }
        for child in view.subviews { if let found = findSubview(ofType: type, in: child) { return found } }
        return nil
    }

    private func collectButtons(in view: NSView, into out: inout [String]) {
        if let b = view as? NSButton, !b.title.isEmpty { out.append(b.title) }
        for child in view.subviews { collectButtons(in: child, into: &out) }
    }
}

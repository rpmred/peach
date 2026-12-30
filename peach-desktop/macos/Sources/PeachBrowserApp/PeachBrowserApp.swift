import AppKit
import PeachBrowserCore
import PeachBrowserUI
import SwiftUI

@main
struct PeachBrowserApp: App {
    @StateObject private var controller: BrowserWorkspaceController

    init() {
        // Ensure a bare SwiftPM executable activates as a real foreground macOS GUI app
        // with focusable windows and TextField keyboard input when launched directly.
        let app = NSApplication.shared
        if app.activationPolicy() != .regular {
            app.setActivationPolicy(.regular)
        }
        let initial = ProcessInfo.processInfo.environment["PEACH_START_URL"].flatMap { URL(string: $0) }
        _controller = StateObject(wrappedValue: BrowserWorkspaceController(modelConfig: .fromEnvironment(), initialURL: initial))
    }

    var body: some Scene {
        WindowGroup("Peach Browser") {
            BrowserWindowView(controller: controller)
                .onAppear {
                    NSApplication.shared.activate(ignoringOtherApps: true)
                }
        }
        .defaultSize(width: 1280, height: 800)
    }
}

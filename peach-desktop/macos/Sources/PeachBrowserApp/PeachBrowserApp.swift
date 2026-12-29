import PeachBrowserCore
import PeachBrowserUI
import SwiftUI

@main
struct PeachBrowserApp: App {
    @StateObject private var controller: BrowserWorkspaceController

    init() {
        let initial = ProcessInfo.processInfo.environment["PEACH_START_URL"].flatMap { URL(string: $0) }
        _controller = StateObject(wrappedValue: BrowserWorkspaceController(modelConfig: .fromEnvironment(), initialURL: initial))
    }

    var body: some Scene {
        WindowGroup("Peach Browser") {
            BrowserWindowView(controller: controller)
        }
        .defaultSize(width: 1280, height: 800)
    }
}

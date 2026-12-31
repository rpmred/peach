import Foundation
import LocalAuthentication

/// Thin iOS bridge for entitled Chromium/Blink (`use_icf = false`).
/// Enforces no silent fallback to WKWebView and gates `needs_presence` via Face ID.
public actor IOSBlinkHostBridge {
    public enum EngineMode: Sendable {
        case entitledBlink
    }

    public let engineMode: EngineMode = .entitledBlink

    public init() {}

    public func confirmPresence(reason: String) async throws -> Bool {
        let context = LAContext()
        var authError: NSError?
        guard context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &authError) else {
            return false
        }
        return try await context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: reason)
    }
}

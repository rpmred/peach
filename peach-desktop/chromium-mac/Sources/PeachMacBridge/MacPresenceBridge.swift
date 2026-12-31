import Foundation
import LocalAuthentication

/// Host-side presence confirmation bridge for `HostGuard`'s `needs_presence`
/// decision on macOS (Touch ID / system password).
public actor MacPresenceBridge {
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

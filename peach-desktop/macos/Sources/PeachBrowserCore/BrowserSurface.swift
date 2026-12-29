import Foundation
import PeachAgent

public struct SurfaceObservation {
    public let message: ObservationMessage
    public let rawJson: String
    public let searchRefs: Set<String>
    public let linkURLs: [String: URL]

    public init(message: ObservationMessage, rawJson: String, searchRefs: Set<String> = [], linkURLs: [String: URL] = [:]) {
        self.message = message
        self.rawJson = rawJson
        self.searchRefs = searchRefs
        self.linkURLs = linkURLs
    }
}

/// Narrow browser engine seam (ADR-0001) decoupling PeachAgent & UI from WebKit internals.
@MainActor
public protocol BrowserSurface: AnyObject {
    var surfaceId: String { get }
    var currentURL: URL? { get }
    var currentTitle: String { get }
    var isLoading: Bool { get }
    var canGoBack: Bool { get }
    var canGoForward: Bool { get }
    var estimatedProgress: Double { get }

    func load(url: URL) async throws
    func goBack() async -> Bool
    func goForward() async -> Bool
    func reload() async
    func stopLoading()
    func observe(observationId: String, limit: Int, includePicture: Bool, hostTools: [ToolSpec]) async throws -> SurfaceObservation
    func execute(proposal: ProposalMessage, observation: ObservationMessage, presenceProofId: String?, maySend: Bool) async -> ReceiptMessage
    func fetchPublicGet(url: URL, getId: String, limit: Int) async -> GetResultMessage
    func captureSnapshotPNG() async throws -> Data
    func setUserActionHandler(_ handler: ((UserActionMessage) -> Void)?)
}

/// Host-trusted tools registered exclusively by the native macOS host (never page HTML/JS).
public enum PeachHostTools {
    public static let readPageSummaryName = "read_page_summary"

    public static func defaultHostTools() -> [ToolSpec] {
        [ToolSpec(name: readPageSummaryName, description: "Read structured headings and prices from the current page", submits: "no", parameters: nil, source: "host")]
    }

    public static func executeReadPageSummary(observation: ObservationMessage) -> String {
        let headings = observation.text.filter { $0.role == "heading" }.map { $0.text }
        let prices = observation.text.map { $0.text }.filter { $0.contains("$") || $0.contains("€") || $0.contains("£") }
        let payload: [String: Any] = ["tool": readPageSummaryName, "source": "host", "title": observation.title, "url": observation.url, "headings": headings, "prices": prices]
        guard let data = try? JSONSerialization.data(withJSONObject: payload, options: [.sortedKeys]),
              let json = String(data: data, encoding: .utf8) else { return "{}" }
        return json
    }
}

import Foundation
import KotlinRuntime
import PeachAgent

/// Configuration for real local (`llama-server` / Ollama) and consented remote HTTP model backends.
public struct PeachModelConfiguration: Equatable, Sendable {
    public var localEndpointURL: String
    public var localModelName: String
    public var remoteProvider: String
    public var remoteEndpointURL: String
    public var remoteModelName: String
    public var remoteApiKey: String
    public var remoteConsentId: String
    public var remoteAllowedOrigins: [String]
    public var remoteAllowAccountPages: Bool

    public init(localEndpointURL: String = "", localModelName: String = "", remoteProvider: String = "openai_compatible", remoteEndpointURL: String = "", remoteModelName: String = "", remoteApiKey: String = "", remoteConsentId: String = "", remoteAllowedOrigins: [String] = [], remoteAllowAccountPages: Bool = false) {
        self.localEndpointURL = localEndpointURL; self.localModelName = localModelName
        self.remoteProvider = remoteProvider; self.remoteEndpointURL = remoteEndpointURL
        self.remoteModelName = remoteModelName; self.remoteApiKey = remoteApiKey
        self.remoteConsentId = remoteConsentId; self.remoteAllowedOrigins = remoteAllowedOrigins
        self.remoteAllowAccountPages = remoteAllowAccountPages
    }

    public static func fromEnvironment(_ env: [String: String] = ProcessInfo.processInfo.environment) -> PeachModelConfiguration {
        let origins = (env["PEACH_REMOTE_ALLOWED_ORIGINS"] ?? "").split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        return PeachModelConfiguration(
            localEndpointURL: env["PEACH_LOCAL_MODEL_URL"] ?? "", localModelName: env["PEACH_LOCAL_MODEL_NAME"] ?? "",
            remoteProvider: env["PEACH_REMOTE_PROVIDER"] ?? "openai_compatible", remoteEndpointURL: env["PEACH_REMOTE_URL"] ?? "",
            remoteModelName: env["PEACH_REMOTE_MODEL"] ?? "", remoteApiKey: env["PEACH_REMOTE_API_KEY"] ?? "",
            remoteConsentId: env["PEACH_REMOTE_CONSENT_ID"] ?? "", remoteAllowedOrigins: origins,
            remoteAllowAccountPages: env["PEACH_REMOTE_ALLOW_ACCOUNT"] == "1"
        )
    }

    public func makeRouter(transport: any RemoteModelTransport = URLSessionRemoteTransport()) -> ModelRouter {
        let local: (any ModelBackend)? = (!localEndpointURL.isEmpty && !localModelName.isEmpty)
            ? LocalModelBackend(adapter: LocalHTTPModelAdapter(endpointURL: localEndpointURL, modelName: localModelName, transport: transport)) : nil
        let consent = RemoteEgressConsent(granted: !remoteConsentId.isEmpty, consentId: remoteConsentId, allowedOrigins: remoteAllowedOrigins, allowAccountPages: remoteAllowAccountPages)
        let prov: RemoteProvider = remoteProvider.lowercased() == "gemini" ? .GEMINI : (remoteProvider.lowercased() == "anthropic" ? .ANTHROPIC : .OPENAI_COMPATIBLE)
        let remote: (any ModelBackend)? = (!remoteEndpointURL.isEmpty && !remoteModelName.isEmpty)
            ? RemoteModelBackend(config: RemoteBackendConfig(provider: prov, endpointUrl: remoteEndpointURL, model: remoteModelName, apiKey: remoteApiKey, extraHeaders: [:]), consent: consent, transport: transport) : nil
        let policy: RoutingPolicy = (local != nil && remote != nil && consent.granted)
            ? RoutingPolicy.Hybrid(escalateOnJudge: true, escalateOnStallOrRetry: true)
            : ((local == nil && remote != nil && consent.granted) ? RoutingPolicy.RemoteOnly.shared : RoutingPolicy.LocalOnly.shared)
        return ModelRouter(policy: policy, local: local, remote: remote, consent: consent)
    }
}

/// Real `URLSession` HTTP JSON transport backing OpenAI-compatible, Gemini, Anthropic, Ollama & `llama-server`.
public final class URLSessionRemoteTransport: KotlinBase, RemoteModelTransport {
    private let session: URLSession
    private let timeoutSeconds: TimeInterval

    public init(session: URLSession = .shared, timeoutSeconds: TimeInterval = 60) {
        self.session = session; self.timeoutSeconds = timeoutSeconds
        super.init()
    }

    public func postJson(endpointUrl: String, headers: [String: String], bodyJson: String) -> String {
        guard let url = URL(string: endpointUrl) else { return "" }
        var req = URLRequest(url: url, timeoutInterval: timeoutSeconds)
        req.httpMethod = "POST"; req.httpBody = bodyJson.data(using: .utf8)
        for (k, v) in headers { req.setValue(v, forHTTPHeaderField: k) }
        final class Box: @unchecked Sendable { var text = ""; var statusCode = 0 }
        let box = Box(); let sem = DispatchSemaphore(value: 0)
        session.dataTask(with: req) { data, resp, err in
            box.statusCode = (resp as? HTTPURLResponse)?.statusCode ?? 0
            if err == nil, (200...299).contains(box.statusCode), let data, let s = String(data: data, encoding: .utf8) {
                box.text = s
            }
            sem.signal()
        }.resume()
        _ = sem.wait(timeout: .now() + timeoutSeconds + 2)
        return box.text
    }
}

/// Local HTTP adapter for `llama-server` / Ollama OpenAI-compatible chat completions endpoints.
public final class LocalHTTPModelAdapter: KotlinBase, LocalModelAdapter {
    public let modelName: String
    public let supportsVision: Bool = false
    private let endpointURL: String
    private let transport: any RemoteModelTransport

    public init(endpointURL: String, modelName: String, transport: any RemoteModelTransport = URLSessionRemoteTransport()) {
        self.endpointURL = endpointURL; self.modelName = modelName; self.transport = transport
        super.init()
    }
    public func isAvailable() -> Bool { !endpointURL.isEmpty && !modelName.isEmpty }

    private static let judgeJsonSchema = """
    {"type":"object","required":["key_points","success","failure_reason"],"properties":{"key_points":{"type":"array","minItems":1,"maxItems":3,"items":{"type":"object","required":["point","shown"],"properties":{"point":{"type":"string"},"shown":{"type":"boolean"}}}},"success":{"type":"boolean"},"failure_reason":{"type":["string","null"]}}}
    """

    /// Build a local OpenAI-compatible chat-completions payload that never combines
    /// `response_format` (`json_schema`) with `tools` (rejected with HTTP 400 by `llama-server`).
    public static func buildRequestBody(modelName: String, request: ModelRequest) -> String {
        let cfg = RemoteBackendConfig(provider: .OPENAI_COMPATIBLE, endpointUrl: "", model: modelName, apiKey: "", extraHeaders: [:])
        let schema = request.structuredOutputJsonSchema ?? (request.isJudge ? Self.judgeJsonSchema : nil)
        let localReq = (schema != nil && (!request.actionSchemas.isEmpty || request.structuredOutputJsonSchema == nil))
            ? ModelRequest(
                observationId: request.observationId,
                task: request.task,
                messages: request.messages,
                actionSchemas: [],
                isJudge: request.isJudge,
                isRetry: request.isRetry,
                pictureId: request.pictureId,
                maxOutputTokens: request.maxOutputTokens,
                structuredOutputJsonSchema: schema
            )
            : request
        return RemoteCodecs.shared.buildRequestBody(config: cfg, request: localReq)
    }

    public func complete(request: ModelRequest) -> String {
        let cfg = RemoteBackendConfig(provider: .OPENAI_COMPATIBLE, endpointUrl: endpointURL, model: modelName, apiKey: "", extraHeaders: [:])
        let raw = transport.postJson(
            endpointUrl: endpointURL,
            headers: RemoteCodecs.shared.buildHeaders(config: cfg),
            bodyJson: Self.buildRequestBody(modelName: modelName, request: request)
        )
        return RemoteCodecs.shared.extractResponseText(provider: .OPENAI_COMPATIBLE, rawJson: raw) ?? ""
    }
}

/// Deterministic offline replay model strictly for CI and deterministic test harnesses.
public final class ReplayScriptedModelAdapter: KotlinBase, LocalModelAdapter {
    public let modelName: String
    public let supportsVision: Bool = false
    private let handler: (ModelRequest) -> String

    public init(modelName: String = "replay-scripted-ci", handler: @escaping (ModelRequest) -> String) {
        self.modelName = modelName; self.handler = handler
        super.init()
    }
    public func isAvailable() -> Bool { true }
    public func complete(request: ModelRequest) -> String { handler(request) }
}

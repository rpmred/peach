import Foundation
import PeachAgent

public struct AgentStepEntry: Identifiable, Equatable {
    public let id: UUID
    public let kind: String
    public let detail: String
    public init(id: UUID = UUID(), kind: String, detail: String) { self.id = id; self.kind = kind; self.detail = detail }
}

public struct PendingGatePrompt: Equatable {
    public let proposalId: String
    public let kind: String // "approval" | "presence"
    public let actionSummary: String
    public let reason: String
}

/// Host session orchestrating `PeachHostBridge`, `HostGuard`, `ModelRouter`, and `BrowserSurface`.
@MainActor
public final class PeachAgentSession {
    public let bridge: PeachHostBridge
    public let surface: BrowserSurface
    public var router: ModelRouter
    public let hostTools: [ToolSpec]

    public private(set) var activeTaskId: String?, activeGrant: GrantMessage?, lastSurfaceObservation: SurfaceObservation?
    public private(set) var stepLog: [AgentStepEntry] = [], pendingProposal: ProposalMessage?, pendingGate: PendingGatePrompt?, pendingQuestion: AskMessage?
    public private(set) var userHasControl: Bool = false, finishedOutcome: String?, finishedText: String?, activeElapsedSeconds: TimeInterval = 0
    private var timerStartedAt: Date?, obsSeq = 0, taskSeq = 0, onChange: (() -> Void)?

    public var phase: AgentPhase { bridge.phase }
    public var isTimerPaused: Bool { [.AWAITING_PERSON, .AWAITING_APPROVAL, .AWAITING_PRESENCE, .IDLE, .FINISHED].contains(phase) }

    public init(surface: BrowserSurface, router: ModelRouter, limit: Int = 6000, hostTools: [ToolSpec] = PeachHostTools.defaultHostTools(), onChange: (() -> Void)? = nil) {
        self.bridge = PeachHostBridge(limit: Int32(limit), modelLooks: false)
        self.surface = surface; self.router = router; self.hostTools = hostTools; self.onChange = onChange
        bridge.configureHost(capabilities: HostCapabilities(
            host: "peach-macos-wkwebview",
            actions: ["read", "scroll", "wait", "navigate", "back", "click", "type", "select", "press", "hover", "batch", "invoke_tool"],
            background: true, handoff: "live", get: true, parallelGet: 4, scan: "none",
            picture: false, adaptation: false, presence: "biometric", passkeys: false,
            helper: router.remote != nil && router.consent.granted, status: true, follow: true
        ))
        surface.setUserActionHandler { [weak self] evt in
            Task { @MainActor in
                guard let self, self.activeTaskId != nil else { return }
                self.log("user", "\(evt.action) \(evt.name ?? "")")
                await self.process(self.bridge.submitUserAction(event: evt))
            }
        }
    }

    public func setChangeHandler(_ handler: (() -> Void)?) { onChange = handler }
    public func applyGrant(_ grant: GrantMessage) { activeGrant = grant; bridge.applyGrant(grant: grant); notify() }
    public func clearGrant() { activeGrant = nil; bridge.clearGrant(); notify() }

    public func startTask(text: String, maxSteps: Int = 12, maxMinutes: Double = 5.0, grant: GrantMessage? = nil) async {
        taskSeq += 1
        activeTaskId = "k-\(taskSeq)"
        pendingProposal = nil; pendingGate = nil; pendingQuestion = nil; userHasControl = false
        finishedOutcome = nil; finishedText = nil; activeElapsedSeconds = 0; timerStartedAt = Date(); stepLog.removeAll()
        if let grant { applyGrant(grant) }
        log("task", text)
        let outs = bridge.startTask(id: activeTaskId!, text: text, surface: surface.currentURL != nil ? surface.surfaceId : nil, maxSteps: Int32(maxSteps), maxMinutes: maxMinutes)
        await process(outs)
    }

    public func stopTask() async {
        guard let tid = activeTaskId else { return }
        pauseTimer(); pendingProposal = nil; pendingGate = nil; pendingQuestion = nil
        log("stop", "Stopped by user"); await process(bridge.stopTask(taskId: tid, reason: "person"))
    }
    public func takeOver() async {
        guard activeTaskId != nil else { return }
        pauseTimer(); userHasControl = true; pendingProposal = nil; pendingGate = nil
        _ = bridge.submitHandoff(surface: surface.surfaceId, to: "user", result: "live"); log("handoff", "User took control")
        await process(bridge.submitControl(surface: surface.surfaceId, holder: "user", reason: "user_takeover"))
    }
    public func resumeFromTakeOver() async {
        guard activeTaskId != nil, userHasControl else { return }
        userHasControl = false; _ = bridge.submitHandoff(surface: surface.surfaceId, to: "agent", result: "live"); log("handoff", "Agent resumed control")
        await process(bridge.submitControl(surface: surface.surfaceId, holder: "agent", reason: "user_resume"))
    }
    public func approvePendingGate(widenedGrant: GrantMessage? = nil) async {
        guard let prop = pendingProposal, pendingGate?.kind == "approval" else { return }
        if let widenedGrant { applyGrant(widenedGrant) }
        bridge.recordSiteApproval(); pendingGate = nil; pendingProposal = nil; log("approve", "Approved \(prop.action)")
        var next = bridge.submitDecision(proposalId: prop.id, decision: "ready")
        await executeApproved(prop, presenceProofId: nil, appendTo: &next); await process(next)
    }
    public func denyPendingGate() async {
        guard let prop = pendingProposal else { return }
        pendingGate = nil; pendingProposal = nil; log("deny", "Denied \(prop.action)")
        await process(bridge.submitDecision(proposalId: prop.id, decision: "denied"))
    }
    public func confirmPendingPresence(proofId: String = "pr-touchid-1") async {
        guard let prop = pendingProposal, pendingGate?.kind == "presence" else { return }
        pendingGate = nil; pendingProposal = nil; log("presence", "Confirmed presence (\(proofId))")
        var next: [BridgeOutput] = []; await executeApproved(prop, presenceProofId: proofId, appendTo: &next); await process(next)
    }
    public func replyToQuestion(answer: String, text: String? = nil) async {
        guard let q = pendingQuestion else { return }
        pendingQuestion = nil; log("reply", text ?? answer)
        await process(bridge.submitReply(questionId: q.id, answer: answer, text: text))
    }

    public func encodeCheckpoint() -> String { bridge.encodeCheckpoint() }
    public func restoreCheckpoint(_ json: String, grant: GrantMessage?) -> Bool {
        let ok = bridge.restoreCheckpoint(checkpointJson: json)
        if ok, let grant { applyGrant(grant) }
        notify(); return ok
    }

    private func process(_ initial: [BridgeOutput]) async {
        var queue = initial; var steps = 0
        while !queue.isEmpty && steps < 80 {
            steps += 1; syncTimer()
            let batch = queue; queue.removeAll()
            let gets = batch.compactMap { $0.get }
            if !gets.isEmpty { queue.append(contentsOf: await runParallelGets(gets)); continue }

            for out in batch {
                if let open = out.open {
                    let dec = bridge.guardAddress(url: open.url, allowLocalNetwork: bridge.isLocalOriginNamedIn(url: open.url))
                    queue.append(contentsOf: bridge.submitDecision(proposalId: open.id, decision: dec.decision))
                    guard dec.decision == "ready", let u = URL(string: open.url) else { log("guard", "Blocked open: \(dec.reason)"); continue }
                    do {
                        try await surface.load(url: u)
                        let r = ReceiptMessage(proposal: open.id, result: "applied", effect: "navigated", observation: nil, matches: nil, presence: nil, adjustments: nil, newSurface: surface.surfaceId, output: nil, steps: nil, type: "receipt")
                        queue.append(contentsOf: bridge.submitReceipt(proposal: nil, receipt: r))
                    } catch {
                        queue.append(contentsOf: bridge.submitReceipt(proposal: nil, receipt: PeachHostBridge.Companion.shared.receipt(proposalId: open.id, result: "failed", effect: "none")))
                    }
                } else if let obsReq = out.observe {
                    obsSeq += 1
                    do {
                        let so = try await surface.observe(observationId: "o-\(obsSeq)", limit: Int(obsReq.limit), includePicture: obsReq.picture, hostTools: hostTools)
                        lastSurfaceObservation = so
                        log("observe", "\(so.message.title) (\(so.message.elements.count) controls)")
                        queue.append(contentsOf: bridge.submitObservation(observation: so.message))
                    } catch { log("error", error.localizedDescription) }
                } else if out.askModel != nil {
                    guard let req = bridge.currentModelRequest(), let callTid = activeTaskId else { continue }
                    let rtr = router
                    let ctx = RouteContext(trigger: bridge.engine.lastRoute.reason, routerState: bridge.routerState, pageOrigin: originOf(lastSurfaceObservation?.message.url), hasAccount: activeGrant?.account == true)
                    let res = await Task.detached(priority: .userInitiated) { rtr.route(request: req, context: ctx) }.value
                    guard activeTaskId == callTid, !userHasControl else { break }
                    switch res.sealedType() {
                    case .success(let ok):
                        queue.append(contentsOf: bridge.submitModelAnswer(observationId: req.observationId, text: ok.value.response.text))
                    case .failure(let fail):
                        let f = fail.value
                        let codeLabel = String(describing: f.code).lowercased()
                        log("error", "\(codeLabel): \(f.reason)")
                        _ = bridge.stopTask(taskId: callTid, reason: "limit")
                        finishedOutcome = "failed"
                        finishedText = "Model error (\(codeLabel)): \(f.reason)"
                        activeTaskId = nil
                        pauseTimer()
                    }
                } else if let prop = out.proposal {
                    let url = prop.url ?? lastSurfaceObservation?.message.url ?? ""
                    let dec = bridge.guardProposal(proposal: prop, searchRefs: lastSurfaceObservation?.searchRefs ?? [], allowLocalNetwork: bridge.isLocalOriginNamedIn(url: url))
                    log("guard", "\(prop.action) -> \(dec.decision): \(dec.reason)")
                    queue.append(contentsOf: bridge.submitDecision(proposalId: prop.id, decision: dec.decision))
                    if dec.decision == "ready" { await executeApproved(prop, presenceProofId: nil, appendTo: &queue) }
                    else if dec.decision == "needs_approval" || dec.decision == "needs_presence" {
                        pendingProposal = prop
                        pendingGate = PendingGatePrompt(proposalId: prop.id, kind: dec.decision == "needs_approval" ? "approval" : "presence", actionSummary: summarize(prop), reason: dec.reason)
                    }
                } else if let ask = out.ask { pendingQuestion = ask; log("ask", ask.text) }
                else if let fin = out.finished { finishedOutcome = fin.outcome; finishedText = fin.text; activeTaskId = nil; pauseTimer(); log("finished", "[\(fin.outcome)] \(fin.text)") }
                else if let err = out.error { log("error", "\(err.code): \(err.text)") }
            }
        }
        syncTimer(); notify()
    }

    private func executeApproved(_ prop: ProposalMessage, presenceProofId: String?, appendTo queue: inout [BridgeOutput]) async {
        guard let obs = lastSurfaceObservation?.message else {
            queue.append(contentsOf: bridge.submitReceipt(proposal: prop, receipt: PeachHostBridge.Companion.shared.receipt(proposalId: prop.id, result: "failed", effect: "none")))
            return
        }
        let maySend = activeGrant?.account == true || activeGrant?.spend != nil || (activeGrant?.allows.contains("submit") == true)
        let rec = await surface.execute(proposal: prop, observation: obs, presenceProofId: presenceProofId, maySend: maySend)
        log("receipt", "\(prop.action) -> \(rec.result) (\(rec.effect))")
        queue.append(contentsOf: bridge.submitReceipt(proposal: prop, receipt: rec))
    }

    private func runParallelGets(_ gets: [GetMessage]) async -> [BridgeOutput] {
        let links = lastSurfaceObservation?.linkURLs ?? [:]
        var resolved: [(Int, GetMessage, URL?)] = []
        for (i, g) in gets.enumerated() {
            let u = g.url.flatMap { URL(string: $0) } ?? g.ref.flatMap { links[$0] }
            resolved.append((i, g, u))
        }
        var ordered = Array<GetResultMessage?>(repeating: nil, count: gets.count)
        await withTaskGroup(of: (Int, GetResultMessage).self) { group in
            for (i, g, target) in resolved {
                guard let target else {
                    ordered[i] = GetResultMessage(id: g.id, url: "", outcome: "failed", observation: nil, transport: nil, adjustments: [], title: nil, text: nil, type: "get_result")
                    continue
                }
                let dec = bridge.guardAddress(url: target.absoluteString, allowLocalNetwork: bridge.isLocalOriginNamedIn(url: target.absoluteString))
                if dec.decision != "ready" {
                    log("guard", "Blocked get \(target.absoluteString)")
                    ordered[i] = GetResultMessage(id: g.id, url: target.absoluteString, outcome: "denied", observation: nil, transport: nil, adjustments: [], title: nil, text: nil, type: "get_result")
                    continue
                }
                let surf = self.surface
                group.addTask { @MainActor in
                    let res = await surf.fetchPublicGet(url: target, getId: g.id, limit: 4000)
                    return (i, res)
                }
            }
            for await (i, res) in group { ordered[i] = res }
        }
        var outs: [BridgeOutput] = []
        for res in ordered.compactMap({ $0 }) {
            log("get", "\(res.url) -> \(res.outcome)")
            outs.append(contentsOf: bridge.submitGetResult(result: res))
        }
        return outs
    }

    private func originOf(_ raw: String?) -> String {
        guard let raw, let u = URL(string: raw), let sch = u.scheme?.lowercased(), let host = u.host?.lowercased() else { return "" }
        return u.port.map { "\(sch)://\(host):\($0)" } ?? "\(sch)://\(host)"
    }
    private func summarize(_ p: ProposalMessage) -> String {
        if let ref = p.ref, let el = lastSurfaceObservation?.message.findElement(ref: ref) { return "\(p.action) \"\(el.name)\"" }
        return p.tool.map { "invoke_tool \($0)" } ?? p.url.map { "\(p.action) \($0)" } ?? p.action
    }
    private func syncTimer() { if isTimerPaused { pauseTimer() } else if timerStartedAt == nil && activeTaskId != nil { timerStartedAt = Date() } }
    private func pauseTimer() { if let s = timerStartedAt { activeElapsedSeconds += Date().timeIntervalSince(s); timerStartedAt = nil } }
    private func log(_ kind: String, _ detail: String) { stepLog.append(AgentStepEntry(kind: kind, detail: detail)); notify() }
    private func notify() { onChange?() }
}

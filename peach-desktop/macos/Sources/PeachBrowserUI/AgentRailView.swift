import PeachAgent
import PeachBrowserCore
import SwiftUI

/// Standard SwiftUI collapsible Peach Agent Rail wired directly to `PeachHostBridge` & `HostGuard`.
public struct AgentRailView: View {
    @ObservedObject public var controller: BrowserWorkspaceController
    @ObservedObject public var tab: BrowserTabState
    @State private var showModelConfig = false

    public init(controller: BrowserWorkspaceController, tab: BrowserTabState) {
        self.controller = controller
        self.tab = tab
    }

    private var session: PeachAgentSession { tab.session }

    public var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Peach Agent")
                    .font(.headline)
                Spacer()
                Text(phaseDescription(session.phase))
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .accessibilityIdentifier("agent-phase-label")
            }

            HStack(spacing: 6) {
                TextField("Ask Peach to browse…", text: $controller.taskDraft)
                    .textFieldStyle(.roundedBorder)
                    .accessibilityIdentifier("agent-task-input")
                    .onSubmit { Task { await controller.runTask() } }
                Button("Run") { Task { await controller.runTask() } }
                    .buttonStyle(.borderedProminent)
                    .disabled(controller.taskDraft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || session.activeTaskId != nil)
                    .accessibilityIdentifier("agent-run-button")
                    .trackControlFrame("agent-run-button")
            }

            if session.activeTaskId != nil {
                HStack(spacing: 8) {
                    Button(session.userHasControl ? "Return to Agent" : "Take Over") {
                        Task { await controller.toggleTakeOver() }
                    }
                    .buttonStyle(.bordered)
                    .accessibilityIdentifier("agent-takeover-button")
                    .trackControlFrame("agent-takeover-button")

                    Spacer()

                    Button("Stop") {
                        Task { await controller.stopTask() }
                    }
                    .buttonStyle(.bordered)
                    .accessibilityIdentifier("agent-stop-button")
                    .trackControlFrame("agent-stop-button")
                }
            }

            if let gate = session.pendingGate {
                GroupBox {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(gate.actionSummary)
                            .font(.subheadline.weight(.semibold))
                        Text(gate.reason)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        HStack(spacing: 8) {
                            if gate.kind == "presence" {
                                Button("Confirm Presence") {
                                    Task { await controller.confirmPresenceGate() }
                                }
                                .buttonStyle(.borderedProminent)
                                .accessibilityIdentifier("agent-confirm-presence-button")
                                .trackControlFrame("agent-confirm-presence-button")
                            } else {
                                Button("Approve") {
                                    Task { await controller.approveGate() }
                                }
                                .buttonStyle(.borderedProminent)
                                .accessibilityIdentifier("agent-approve-button")
                                .trackControlFrame("agent-approve-button")
                            }
                            Button("Deny") {
                                Task { await controller.denyGate() }
                            }
                            .buttonStyle(.bordered)
                            .accessibilityIdentifier("agent-deny-button")
                            .trackControlFrame("agent-deny-button")
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            }

            if let question = session.pendingQuestion {
                GroupBox {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(question.text)
                            .font(.caption)
                        TextField("Reply…", text: $controller.questionReplyDraft)
                            .textFieldStyle(.roundedBorder)
                        HStack(spacing: 6) {
                            Button("Yes") { Task { await controller.replyYes() } }
                                .buttonStyle(.bordered)
                            Button("No") { Task { await controller.replyNo() } }
                                .buttonStyle(.bordered)
                            Button("Send") { Task { await controller.replyText() } }
                                .buttonStyle(.borderedProminent)
                                .disabled(controller.questionReplyDraft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            }

            if let answer = session.finishedText {
                GroupBox("Result") {
                    Text(answer)
                        .font(.callout)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }

            Divider()

            ScrollView {
                LazyVStack(alignment: .leading, spacing: 6) {
                    ForEach(session.stepLog) { entry in
                        VStack(alignment: .leading, spacing: 2) {
                            Text(entry.kind.uppercased())
                                .font(.caption2.monospaced())
                                .foregroundStyle(.secondary)
                            Text(entry.detail)
                                .font(.caption)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            DisclosureGroup("Model", isExpanded: $showModelConfig) {
                VStack(alignment: .leading, spacing: 6) {
                    TextField("Local endpoint URL", text: $controller.modelConfig.localEndpointURL)
                        .textFieldStyle(.roundedBorder)
                    TextField("Local model name", text: $controller.modelConfig.localModelName)
                        .textFieldStyle(.roundedBorder)
                    Divider()
                    TextField("Remote endpoint URL", text: $controller.modelConfig.remoteEndpointURL)
                        .textFieldStyle(.roundedBorder)
                    TextField("Remote model name", text: $controller.modelConfig.remoteModelName)
                        .textFieldStyle(.roundedBorder)
                    SecureField("Remote API key", text: $controller.modelConfig.remoteApiKey)
                        .textFieldStyle(.roundedBorder)
                    TextField("Remote consent ID", text: $controller.modelConfig.remoteConsentId)
                        .textFieldStyle(.roundedBorder)
                    Button("Apply") {
                        controller.applyModelConfiguration(controller.modelConfig)
                    }
                    .buttonStyle(.bordered)
                }
                .padding(.top, 4)
            }
            .font(.caption)
        }
        .padding(10)
        .background(Color(nsColor: .windowBackgroundColor))
    }

    private func phaseDescription(_ phase: AgentPhase) -> String {
        switch phase {
        case .IDLE: "Ready"
        case .OBSERVING: "Observing"
        case .DECIDING: "Thinking"
        case .AWAITING_APPROVAL: "Approval Needed"
        case .AWAITING_PRESENCE: "Confirm Presence"
        case .AWAITING_PERSON: "Waiting on You"
        case .EXECUTING: "Acting"
        case .VERIFYING: "Verifying"
        case .FINISHED: "Finished"
        }
    }
}

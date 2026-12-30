import PeachAgent

// 1. Legacy v1 PageContext revocation smoke (must remain intact)
let page = PageContext()
precondition(page.observe(json: """
    {"version":1,"id":"a","kind":"live","headings":[{"ref":"h","text":"Heading"}],"capabilities":["scrollToHeading"]}
    """))
precondition(page.checkHeading(id: "a", ref: "h") == "ready")
page.invalidate()
precondition(page.checkHeading(id: "a", ref: "h") == "stale")

// 2. Frozen v2.1 PeachHostBridge + HostGuard + Checkpoint smoke via Kotlin 2.5.0 Swift Export
let bridge = PeachHostBridge(limit: 6000, modelLooks: false)
let caps = HostCapabilities(
    host: "macos-smoke",
    actions: ["click", "type", "select", "scroll", "back", "wait", "press", "batch"],
    background: true,
    handoff: "live",
    get: true,
    parallelGet: 4,
    scan: "none",
    picture: false,
    adaptation: false,
    presence: "biometric",
    passkeys: false,
    helper: false,
    status: true,
    follow: true
)
bridge.configureHost(capabilities: caps)

let grant = PeachHostBridge.Companion.shared.grant(
    id: "g-1",
    task: "k-1",
    origins: ["https://shop.example"],
    allows: ["read", "navigate", "interact", "submit"],
    account: true,
    expires: "2099-01-01T00:00:00Z",
    spendMax: "50.00",
    spendCurrency: "USD"
)
bridge.applyGrant(grant: grant)

let startOut = bridge.startTask(
    id: "k-1",
    text: "Check http://127.0.0.1:8080/store/ and buy kettle",
    surface: "s-1",
    maxSteps: 10,
    maxMinutes: 5.0
)
precondition(startOut.first?.observe?.surface == "s-1")
precondition(bridge.phase == AgentPhase.OBSERVING)
precondition(bridge.isLocalOriginNamedIn(url: "http://127.0.0.1:8080/store/cart"))
precondition(!bridge.isLocalOriginNamedIn(url: "http://127.0.0.1:80/admin"))

let obs = PeachHostBridge.Companion.shared.observation(
    id: "o-1",
    surface: "s-1",
    url: "https://shop.example/checkout",
    title: "Checkout",
    load: "settled",
    barrierKind: "none",
    text: [PeachHostBridge.Companion.shared.textItem(ref: "t0", role: "paragraph", text: "Price: $29.00")],
    elements: [
        PeachHostBridge.Companion.shared.element(ref: "e0", role: "textbox", name: "Password", enabled: true, submits: nil, secret: true, filled: false, group: nil),
        PeachHostBridge.Companion.shared.element(ref: "e1", role: "button", name: "Pay now", enabled: true, submits: "yes", secret: false, filled: false, group: nil),
        PeachHostBridge.Companion.shared.element(ref: "e2", role: "link", name: "Details", enabled: true, submits: "no", secret: false, filled: false, group: nil),
    ],
    complete: true
)
let obsOut = bridge.submitObservation(observation: obs)
precondition(obsOut.first?.askModel != nil)
precondition(bridge.currentModelRequest()?.messages.first?.cacheable == true)

// HostGuard enforces secret denial, payment biometric confirmation, and clean link readiness
let secretDecision = bridge.guardProposal(
    proposal: PeachHostBridge.Companion.shared.typeProposal(id: "p-s", observationId: "o-1", ref: "e0", text: "pw"),
    searchRefs: Set<String>(),
    allowLocalNetwork: false
)
precondition(secretDecision.decision == "denied")

let propOut = bridge.submitModelAnswer(observationId: "o-1", text: "{\"action\":\"click\",\"ref\":\"e1\"}")
let proposal = propOut.first!.proposal!
let payDecision = bridge.guardProposal(proposal: proposal, searchRefs: Set<String>(), allowLocalNetwork: false)
precondition(payDecision.decision == "needs_presence")

// Checkpoint survives background kill & restore into fresh PeachHostBridge
let checkpoint = bridge.encodeCheckpoint()
let restored = PeachHostBridge()
precondition(restored.restoreCheckpoint(checkpointJson: checkpoint))
precondition(restored.phase == AgentPhase.EXECUTING)

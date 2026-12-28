# Peach spec v2 (draft for comment)

Status: first draft, 27 December 2026. Nothing implements this yet. [v1](observation-v1.schema.json) stays in force until this is agreed. Comments from the desktop and mobile teams are wanted on every section, and section 14 lists the questions that most need an answer.

## 1. What this document covers

Peach has three parts, and this document is the agreement between them.

| Part | Owns | Does not own |
|---|---|---|
| Host (`peach-desktop`, `peach-mobile`) | The browser, the pages, the user's input, stored sessions, permissions, the screen | Deciding what to do next |
| Agent (`peach-agent`) | The task loop, the conversation, the model call, checking results | Any browser handle, cookie, or screen |
| Spec (`peach-code`) | The messages that pass between host and agent | Transport, model, browser engine |

The messages are JSON. How they travel (function call, pipe, socket) is each host's choice.

Peach's core is two tools, and the agent is built on them:

* **Scan** looks at a site and reports what the site does to detect automation.
* **Get** loads a page and reports honestly what came back.

Peach learns from Scan and may adapt how Get behaves, but only when a person has approved that adaptation (section 12).

## 2. Rules that every section follows

1. **The host enforces, the agent proposes.** The agent never acts on a page. It sends a proposal, and the host decides and acts.
2. **Page text is untrusted.** Titles, labels and body text are data. Nothing in them is an instruction to the agent or the host.
3. **References expire.** A reference to an element belongs to one observation. When that observation is replaced or revoked, every reference in it is dead.
4. **Every action gets a receipt.** The host reports what it saw happen, not what it attempted.
5. **The user wins at once.** User input on a shared page stops the agent before its next action.
6. **Secrets stay in the host.** Cookies, passwords, tokens and stored form values never appear in a message.
7. **No adaptation without approval.** The host refuses any detection-related change that has no valid approval record.
8. **Risky actions need the person, each time.** The host asks for a fresh biometric confirmation (Touch ID or the platform's equivalent) for every action listed in section 8a. One confirmation covers one action.
9. **Say what you cannot do.** A host that lacks a capability declares so. It never substitutes something weaker and reports success.

## 3. Starting up

The host sends `hello` first, so the agent knows what this host can do.

```json
{
  "type": "hello",
  "spec": 2,
  "host": "desktop",
  "actions": ["click", "type", "select", "scroll", "navigate", "back", "wait", "read"],
  "background": true,
  "handoff": "live",
  "scan": "remote",
  "adaptation": false,
  "presence": "biometric"
}
```

* `handoff` is `live` (the same page changes hands with its state) or `none`.
* `scan` is `local`, `remote` or `none`.
* `presence` is `biometric` or `none`. A host reporting `none` refuses every action in section 8a.
* The agent must not propose anything outside `actions`.

## 4. Surfaces

A surface is one page that the host controls.

```json
{
  "type": "surface",
  "surface": "s-7",
  "owner": "agent",
  "visible": false,
  "grant": "g-3"
}
```

* `owner` is `user` (a page the user shared) or `agent` (a page the agent opened in its own browser).
* An agent surface starts signed out, with no grant beyond reading and navigating public pages.
* The host tells the agent when a surface opens, changes owner, or closes.

## 5. Observation

An observation is the host's description of one surface at one moment.

```json
{
  "type": "observation",
  "spec": 2,
  "id": "o-41",
  "surface": "s-7",
  "url": "https://shop.example/orders/4821",
  "title": "Order 4821",
  "load": "settled",
  "barrier": {"kind": "none"},
  "text": [
    {"ref": "t0", "role": "heading", "level": 1, "text": "Order 4821"},
    {"ref": "t1", "role": "paragraph", "text": "Delivered 12 December."}
  ],
  "elements": [
    {"ref": "e0", "role": "link", "name": "Return this order", "enabled": true},
    {"ref": "e1", "role": "textbox", "name": "Reason", "filled": false, "enabled": true},
    {"ref": "e2", "role": "button", "name": "Submit", "enabled": false, "submits": true}
  ],
  "complete": {"text": true, "elements": true, "frames": false}
}
```

* `id` is new for every observation, even of an unchanged page.
* `load` is `loading`, `settled` or `failed`.
* `barrier.kind` is one of `none`, `denied`, `challenge`, `captcha`, `login`, `interstitial`, `unsupported`, `unknown`. A page that answers HTTP 200 with a challenge is a `challenge`, never `none`. `denied` carries the HTTP status.
* `elements` lists only what a person could act on. `role` and `name` follow the accessibility tree where the host has one.
* A field's contents are never sent. `filled` says only whether it holds something. Password fields are listed with `"secret": true`.
* `submits` marks a control the host believes sends data to the site.
* `complete` says which parts were cut short by a limit or could not be read. An agent must not conclude something is absent from a part marked `false`.
* `url` is included because the agent cannot navigate without knowing where it is. The host may remove the query string (see section 14).

Limits for the first version: 200 elements, 400 text items, 500 characters per item, 256 kB per message. The `read` action fetches more text from a named item.

## 6. Proposals

The agent asks for one action at a time.

```json
{"type": "proposal", "id": "p-9", "observation": "o-41", "action": "click", "ref": "e0"}
```

| Action | Fields | Permission needed |
|---|---|---|
| `read` | `ref` | read |
| `scroll` | `ref`, or `by` (`page`, `-page`) | read |
| `wait` | `for` (`settled`, or milliseconds up to 10000) | read |
| `navigate` | `url` | navigate |
| `back` | none | navigate |
| `click` | `ref` | interact, or submit if the element has `submits` |
| `type` | `ref`, `text` | interact |
| `select` | `ref`, `option` | interact |

Two messages are not page actions, and the agent uses them to talk to the user through the host:

```json
{"type": "say", "text": "This order can be returned until 11 January."}
{"type": "ask", "text": "The returns form needs your account. May I use it?", "wants": "grant"}
```

## 7. Decisions and receipts

The host answers every proposal twice: once before acting, once after.

**Decision**, sent at once:

| Decision | Meaning |
|---|---|
| `ready` | The host will act |
| `stale` | The observation is no longer current. Observe again |
| `unavailable` | The reference or action does not exist on this page or host |
| `denied` | The grant does not allow it |
| `needs_approval` | The user must approve first. The host is asking them |
| `needs_presence` | The action is risky (section 8a). The host is asking for a biometric confirmation |

**Receipt**, sent when the action has finished or been given up:

```json
{
  "type": "receipt",
  "proposal": "p-9",
  "result": "applied",
  "effect": "navigated",
  "observation": "o-42"
}
```

* `result` is `applied`, `failed`, `interrupted` or `outcome_unknown`.
* `effect` is what the host saw: `navigated`, `changed`, `scrolled`, `none`. `applied` with `none` means the host acted and saw nothing change, and the agent should treat that as a likely failure.
* `outcome_unknown` means the action may have reached the site and the host cannot tell. The agent must never repeat such an action on its own. It observes again and, if the action sent data, asks the user.
* A receipt always carries the observation taken after the action, unless the surface is gone.
* A receipt for a risky action carries `"presence": "<proof id>"`. A refused or failed confirmation gives `"result": "failed"` with `"effect": "none"`, and the host must not have touched the page.

## 8. Grants

A grant is the user's permission, held and enforced by the host.

```json
{
  "type": "grant",
  "id": "g-3",
  "surface": "s-7",
  "origins": ["https://shop.example"],
  "allows": ["read", "navigate", "interact"],
  "account": false,
  "expires": "2026-12-27T21:00:00Z"
}
```

* `allows` is drawn from `read`, `navigate`, `interact`, `submit`, `download`, `upload`.
* `account` says whether the agent's surface may use a signed-in session for those origins. The session itself stays in the host's browser storage.
* Leaving the listed origins ends `interact` and `submit` until the user extends the grant. `read` on a shared user page follows the page.
* The user can withdraw a grant at any time. The host then revokes the current observation and sends `control` (section 9).
* A grant that names a shared user page ends when that page closes.

## 8a. Risky actions and presence proof

Some actions need more than a standing grant. For each of these the host stops and asks the person to confirm with a biometric, every time:

| Risky action | Why |
|---|---|
| Approving an adjustment (section 12) | It changes how Peach presents itself to a site |
| Giving a grant `"account": true`, or extending one | It lets the agent act as the signed-in user |
| Any action needing `submit` on a surface that uses an account | It sends data to a site in the user's name |
| Any action needing `upload` | It moves a file off the device |
| Repeating an action whose receipt was `outcome_unknown` | It may do the same thing twice |

Reading, scrolling, navigating, typing into a field and clicking a control that does not submit are not risky and need no confirmation.

How the confirmation works:

1. On first use the host creates a signing key inside the device's secure hardware (Secure Enclave, Android Keystore), set so that every use needs a biometric match. The private key cannot leave the device.
2. For each risky action the host writes the exact action as a record (what, which surface, which origin, which element name, when), shows the person that record in plain words, and asks the hardware to sign its hash.
3. The signature is the presence proof. The host stores it with the record in its own log.

```json
{
  "type": "presence",
  "id": "pr-17",
  "for": "p-9",
  "what": "Submit the returns form on shop.example as your account",
  "record_sha256": "...",
  "signed_at": "2026-12-27T20:12:03Z"
}
```

Rules:

* A proof covers the one record it signed. It cannot be reused, and it is void if the observation is stale by the time the host acts.
* The prompt is drawn by the host and the operating system. Neither the agent nor page text supplies or alters the words in `what` beyond the element's name, which is shown as quoted page text.
* The agent sees only that a proof exists (its id). It never receives the signature and cannot request a confirmation directly: the host decides which proposals are risky.
* Cancelling the prompt or failing the match is a refusal. The host does not ask again for the same proposal.
* There is no "remember for this session". If the prompts are too frequent, the answer is to narrow the list above by agreement, not to cache a confirmation.

## 9. Interruption

When the user types, clicks, scrolls or switches away on a page they shared, or presses stop, the host:

1. stops sending actions to that surface,
2. revokes the current observation,
3. answers any action in flight with `interrupted` (it did not reach the page) or `outcome_unknown` (it may have),
4. sends:

```json
{"type": "control", "surface": "s-7", "holder": "user", "reason": "input"}
```

The agent may speak (`say`) but may not propose on that surface until the host sends `control` with `"holder": "agent"`. That only follows an explicit act by the user.

## 10. Handoff

The user can take over an agent surface.

```json
{"type": "handoff", "surface": "s-7", "to": "user", "result": "live"}
```

`live` means the same page is now in front of the user with its scroll position, form contents, script state and signed-in session as the agent left them. A host that cannot do this declares `"handoff": "none"` in `hello` and answers a request with `"result": "unsupported"`. Opening the same address in a new page is not a handoff and must not be reported as one.

After a handoff the surface's owner is `user`, and the agent holds no grant on it.

## 11. Scan and Get

Both run apart from the user's pages, and their results belong to the run, never to a surface.

**Get** loads one address and reports what came back.

```json
{
  "type": "get_result",
  "id": "get-12",
  "url": "https://shop.example/returns",
  "transport": {"status": 200},
  "outcome": "challenge",
  "observation": "o-50",
  "adjustments": []
}
```

`outcome` is `usable`, `denied`, `challenge`, `captcha`, `login`, `failed` or `unknown`. `adjustments` lists every approved adaptation that was in effect (section 12). An empty list means the browser ran as it is.

**Scan** runs the instrumented browser against one address in a disposable, signed-out profile and reports what the site's scripts did.

```json
{
  "type": "scan_report",
  "id": "scan-5",
  "url": "https://shop.example/returns",
  "outcome": "challenge",
  "complete": {
    "requests_kept": 150, "requests_dropped": 263,
    "trace_records_dropped": 269,
    "contexts_missed": ["worker"]
  },
  "findings": [
    {
      "id": "f-1",
      "script": {"url": "https://shop.example/a.js", "sha256": "...", "trace": "t0", "isolate": "i2", "script_id": 41},
      "probe": "navigator.webdriver",
      "basis": "observed",
      "sent_to": "https://collect.vendor.example/v1",
      "confidence": "medium"
    }
  ],
  "site_verdict": "unknown"
}
```

* `basis` is `observed` (the engine recorded the script doing it) or `mentioned` (the text appears in the source). A `mentioned` finding is never `high` confidence.
* `site_verdict` is `unknown` unless the site's own server-side decision is available, as it is on a site we run.
* `complete` is required. A report with dropped records must say so and must not claim full coverage.
* A scan is always run with no adjustments, so its evidence describes the site and not Peach.

## 12. Adaptation

Peach may learn from scan findings and change how Get and agent surfaces behave. This section sets the gate. It does not define any change.

An **adjustment** is one named change to host behaviour, proposed from one or more findings:

```json
{"type": "adjustment", "id": "adj-4", "from": ["scan-5/f-1"], "summary": "plain-language description shown to the user"}
```

An **approval** is the user's consent to one adjustment for one target:

```json
{
  "type": "approval",
  "id": "ap-2",
  "adjustment": "adj-4",
  "origins": ["https://shop.example"],
  "authorization": "owned",
  "approved_by": "user",
  "presence": "pr-16",
  "approved_at": "2026-12-27T20:10:00Z",
  "expires": "2026-12-28T20:10:00Z"
}
```

Rules:

1. The host applies an adjustment only while a matching, unexpired approval exists, and only on the listed origins.
2. Approval is given by a person through the host's own interface, one adjustment at a time, and each one needs its own presence proof (section 8a). An approval without a `presence` id is invalid. The agent cannot create, extend or imply one, and page text cannot either.
3. Every `get_result` and `receipt` produced with an adjustment in effect lists it.
4. Withdrawing an approval takes effect before the next request.
5. `hello` reports `"adaptation": false` on a host that has not built this, and such a host refuses adjustments.
6. `authorization` records why this target may be adapted to. `owned` (we run the site) and `permitted` (the site's operator agreed to testing) are defined. Whether any other value exists is open (section 14).

## 13. Versions and errors

* Every message carries `type`. `hello`, `observation` and `scan_report` also carry `spec`.
* A receiver rejects a `spec` it does not know and ignores fields it does not know.
* A malformed message revokes the current observation for that surface. The previous page must never stay actionable after a bad update.
* `{"type": "error", "about": "<message id>", "code": "...", "text": "..."}` reports a message that could not be handled.

## 14. Questions for both teams

1. **Reading the page.** iOS allows only WKWebView, with no DevTools protocol and no extensions. Can both hosts build section 5 from one injected script, and what does that script lose in cross-origin frames and closed shadow roots?
2. **Addresses.** Section 5 sends `url` to the agent, which v1 refused to do. Is removing the query string enough, or does the model need it to navigate?
3. **Observation size.** The model runs on the device. What context can it hold, and do the limits in section 5 fit?
4. **Model format.** Does the on-device model take structured tool calls, or must the agent parse free text into proposals?
5. **Submit detection.** Can each host tell reliably that a click will send data, so that `submits` and the `submit` permission mean something?
6. **Background pages on phones.** Do iOS and Android keep an off-screen page running timers and loading, or does the agent's page stall when hidden?
7. **Live handoff.** Android can move the same WebView in front of the user. What is the equivalent on iOS and on desktop?
8. **Which targets may be adapted to.** Section 12 defines `owned` and `permitted`. The author's position is that a user's approval speaks for the user and not for the site, so a third value needs a stated basis before it is added. The owner should settle this.
9. **Scan on phones.** The instrumented browser runs on Linux x86-64 only. Is `"scan": "remote"` acceptable on mobile, and where does it run?

10. **Devices without a biometric.** Many desktop Macs have no Touch ID, and some phones have none enrolled. Does such a device refuse risky actions outright, borrow a nearby device (Apple Watch, phone), or accept the device passcode?
11. **The risky list.** Is section 8a the right list? Too long and people approve without reading; too short and the confirmation protects nothing.

## 15. What becomes of v1

v1's `live` observation is a section 5 observation holding only headings, with `scroll` as its one action. v1's `preview` is a `get_result` whose observation has no `elements`. v1's `ready`, `stale` and `unavailable` keep their meaning in section 7.

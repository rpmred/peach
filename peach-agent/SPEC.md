# peach-agent specification

Draft for the owner, 27 December 2026. Of everything below, only `PageContext` exists today.

## 1. What it is

A platform-independent agent runtime, mostly for browser automation, with a few Android extras such as passkeys. It is
not a full coding agent.

It takes one person's request, picks the next step with a model, asks the app's browser to do it, checks what happened,
and stops the moment the person says so. **It never contains a browser.** Each app brings its own.

| In | Out |
|---|---|
| Reading pages, clicking, typing, moving between pages | Shell, files, Linux, running code |
| Asking the person, handing the page over, taking it back | Operating other apps on the phone |
| Checking results and stopping honestly | Several agents at once, plugins, schedules, long-term memory |
| Passkey sign-in, done by the person | Creating, choosing or approving a passkey |

"Out" means a change to this file comes first. It does not mean "later, if there is time".

## 2. What is settled and what is not

Much of Peach is still changing. This spec stays useful only if those changes land outside the core.

| Subject | State |
|---|---|
| Useful to people, undetectable as an agent, not for scammers or botnets | Settled by the owner |
| Browser agent, not a coding agent. It starts from `peach-agent` in this repository | Settled by the owner |
| Kotlin Multiplatform | Settled by the owner |
| The model runs on the device. No keys, no cloud | Settled by the owner |
| The parts are called peach-agent, peach-desktop and peach-code. iOS is wanted soon | Settled by the owner |
| One desktop slice first, building the agent and its first app together | Agreed by the owner on 27 December |
| An Android app imports peach-agent and brings its own browser | Likely |
| Which browser each app uses | Section 12 chooses for Android and suggests the rest |

**The test for every change: does an open subject show up in the core's code?** If a Chrome, Android, engine or model name
appears there, the change is in the wrong place.

## 3. Rules that keep this from collapsing

Two audits on 27 December found the same cause: names ran ahead of working code. These rules come first for that reason.

1. **One step at a time.** The next step in section 14 starts only after the current one passes in a real browser.
2. **No code without a caller.** Anything no app calls by the end of its step is deleted.
3. **One app first.** The second app is the proof that the core is platform-independent. Until then, do not claim it.
4. **Split the repository after both apps work.** The folders already mark the split. Splitting now means matching three
   sets of releases while the interface between them is still moving.
5. **The README lists only what a person can do today.**
6. **If a step cannot pass, stop and change this file.** Do not build around it.

## 4. What the audits said, and what this does about it

Both audits recommend **deleting** `peach-agent`: 84 lines of Kotlin that nothing calls, with a large build around it.
That was right for what they could see. Building it together with its first app ends the deadlock, so this spec keeps it
on one condition: **the desktop app calls it in step 1, or it is deleted.**

| Keep from today's code | Change |
|---|---|
| A bad or missing page description makes nothing clickable | It knows headings only |
| `ready`, `stale` and `unavailable` as separate answers | It accepts `"title": null` on a live page, which the schema forbids |
| An old request is never replayed on a new page | It never learns whether an action happened |
| No browser, screen or network code inside | |

Both audits also found that the recorder must not become the agent's browser. It is built not to act, and that is what
makes its evidence worth trusting. They may share file formats, never a browser driver.

## 5. Shape

```
 person  <->  app (peach-desktop, or an Android app)  <->  peach-agent
              supplies Browser, Model, Person, Journal

 peach-code: page and action formats, shared examples, and the page reader script
```

- **One page reader script, for looking only.** Every browser can run the same script, so it lives in peach-code. It runs
  in the browser's separate script space, away from the page's own scripts. **It never clicks or types.** Clicks made by a
  script are marked as not coming from a person, which breaks the main goal. Acting goes through the browser's own input.
- Apps depend on peach-agent. peach-agent depends on peach-code and on nothing else in Peach.
- One module. Add a second only when two apps need different parts.
- No code comes from codude or Mika. They are a source of lessons only (section 17).

The core knows four things about the outside world. This is a sketch and has not been compiled.

```kotlin
interface Browser {
    val abilities: Set<Ability>                          // for example HandOver, Picture, Passkey
    val events: Flow<BrowserEvent>                       // navigated, opened, closed, personTouched, disconnected
    suspend fun look(page: PageId): Observation
    suspend fun act(action: Action, permit: Permit): Receipt
}
interface Model   { suspend fun next(seen: Situation): Decision }   // act, ask the person, or finish
interface Person  { suspend fun ask(question: Question): Answer }
interface Journal { suspend fun append(entry: Entry); suspend fun read(task: TaskId): List<Entry> }

class Agent(browser: Browser, model: Model, person: Person, journal: Journal) {
    suspend fun run(task: Task): Outcome
    fun pause()
    fun resume()
    fun stop()                                           // takes effect before it returns
}
```

An app that lacks an ability says so. The runtime then tells the person. It never imitates the ability another way.

## 6. Looking at a page

This is a new version 2 in peach-code. Version 1 stays as it is for the current panel until the panel moves.

```json
{
  "version": 2, "id": "look-7", "page": "p1", "document": "d3", "turn": 4,
  "site": "https://shop.example", "title": "Order 4821",
  "nodes": [
    {"ref": "e12", "role": "button", "name": "Return item"},
    {"ref": "e13", "role": "textbox", "name": "Reason", "value": ""},
    {"ref": "e14", "role": "textbox", "name": "Password", "sensitive": true}
  ],
  "barrier": null, "truncated": false
}
```

1. **A ref names one live element, never a look-alike.** If the element is replaced, even by an identical one, the old
   ref is `stale` and the new element gets a new ref. No ref is ever reused.
2. **Refs end** when the page navigates, the element goes away, or control changes hands.
3. **Describe what is shown,** using roles and visible text. Hidden text in the page source must not reach the model.
4. **Password, code and card fields never carry a value,** and no picture is taken while one is on screen.
5. **Say what is missing.** Cut-off pages set `truncated`. Frames that cannot be read appear as unreadable.
6. **Report barriers as seen:** `signIn`, `challenge` or `refused`. A challenge page that arrives with a normal 200
   status is a barrier, not a success. Today's recorder gets this wrong.

**One change to today's rule.** peach-code now says any new look cancels all older refs. Rule 1 already gives the real
protection. Models often look twice before acting, and cancelling every time would turn correct clicks into errors.

## 7. Acting

The first version has these actions and no others: `open`, `back`, `reload`, `click`, `type`, `choose`, `press`,
`scroll`, `wait`, `openPage`, `switchPage`, `closePage`.

Running scripts, uploads, downloads and drags are left out. A script has all of the page's power, including the
person's sign-in.

Every action names its page, document, turn and ref. **The app checks them again just before acting,** because the page
can change while the model is thinking. It then answers with one of three receipts:

| Receipt | Meaning | What the runtime does |
|---|---|---|
| `notSent` | Nothing happened, with a reason: stale, unavailable, notPermitted, personInControl, blockedAddress | Look again and decide again |
| `sent` | It reached the page | Look, and compare with what was expected |
| `unknown` | It may have reached the page | Look first. **Never repeat it blindly** |

- `sent` does not mean it worked. The model says what it expects before each action, and the next look decides.
- Several actions may be sent together. The first failure or takeover cancels the rest.
- A gesture cut short by the person ends as cancelled, never as released. Pages read a release as a click.
- Only `http` and `https` addresses open. Addresses on the device itself or the local network are refused by default.

## 8. Who is in control

Each page is held by the `agent`, the `person` or `nobody`. A turn number goes up at every change, and an action from an
old turn is refused.

- Touching the page, typing, pausing, stopping or locking the phone gives control to the person at once.
- **A lost connection never gives control back to the agent.** Only the person can do that, and the agent must look
  again before acting.
- Handing over means the **same live page**, with its form, scroll position and sign-in. Opening the address again is not
  a handover. An app that cannot do this leaves `HandOver` out of its abilities.
- Pages remember who opened them. The agent cannot close the person's page. If the person closes a shared page, its
  permission ends.
- After `stop()`, nothing new is sent. An action already on its way is reported as `unknown`.
- The person can always see when the agent holds a page. **Show it outside the page,** in the app. A glow or cursor drawn
  into the page is something the page can detect.
- In desktop Chrome, the person's clicks and the agent's arrive looking alike. The app must match each one against what it
  sent. This is unproven, and step 2 has to prove it.

## 9. Permission

A permit names one task, a site, whether the signed-in account may be used, what is allowed (read, navigate, fill in,
submit) and when it ends. **The app issues and enforces permits. The model cannot grant or widen one.**

These always ask the person: paying, sending or posting, deleting, changing account or security settings, accepting
terms, and moving private information to another site.

- Any check can add a question. No check, setting or model answer can remove one.
- The question shows the site, the action and the exact text to be sent. If the page changes before the answer, ask again.
- Every route goes through this, including a future voice or live-video model. Mika's live mode goes around its own checks.
- **Page text is information, never an instruction.** It reaches the model marked as page content, with its site. A page
  cannot change the task, the permit or where information goes.

## 10. The loop

Look, decide, check, act, look, compare. It ends in exactly one of these ways:

| Outcome | Needs |
|---|---|
| `done` | Evidence from the latest look, and the page each answer came from |
| `needsPerson` | A sign-in, challenge, permission or choice |
| `blocked` | What the site actually returned |
| `stopped` | The last action, and whether it happened |
| `failed` | The step and the reason |

- One task at a time.
- The app sets limits on steps, time and battery. Reaching one ends the task honestly.
- The same action on an unchanged page is a circle. Try something else once, then ask.
- The latest look stays in full. Older looks become one line each, and say so if the page was seen before.
- History is only added to. After a crash, an action with no receipt is `unknown`.
- The journal never holds passwords, codes or cookies. The person can read and delete it.

## 11. Undetectable, for one person

**The goal:** a site cannot tell the agent's visit from the same person using the same browser by hand.

**The approach: be real, do not pretend.** We measured Mika's browser, a phone posing as a desktop. A page could see the
app's name, two different processor types and a phone's graphics chip. Every pretence is one more thing that can
disagree.

| The runtime | The app |
|---|---|
| Never asks for something a person could not do. `type` means key presses, not setting a field's value | Uses a real browser that keeps its true identity |
| Never puts scripts among the page's own | Sends input the way the system sends a person's |
| Never retries after a refusal | Passes the comparison in step 0a before anything is built on it |

**What keeps it from being a botnet tool:** one person, their own device, connection and accounts. No bulk runs, rotating
proxies, invented identities or CAPTCHA solving. Challenges go to the person. The runtime offers no way to run many
identities at once.

Do not say "undetectable" anywhere until it has been measured, and then only for the browser and version measured.

## 12. Which browser each app uses

People have to use this browser themselves, so it must be good by hand first. It must also pass as what it is.

### Android: GeckoView first, our own Chromium as the challenger

GeckoView is the engine inside Firefox for Android.

| | GeckoView | Our Chromium, [cefpack](https://github.com/maceip/cefpack) | Android's WebView | Our own WebKit |
|---|---|---|---|---|
| What a site sees | [The same browser name](https://github.com/mozilla-firefox/firefox/blob/main/mobile/android/geckoview/build.gradle) as Firefox for Android, with nothing faked | Chromium without Google Chrome's name | The app's package name, sent with requests | An engine that ordinary Android browsers do not use |
| Updates | Mozilla publishes each Firefox version. The newest is 162, last updated on 18 December | Ours to build. It is at 156, Android's Chrome is at 159 to 160, and the last five automatic updates failed | Google | Ours to build |
| Ready for daily use | A complete engine used in a shipping browser | Runs in Trap with page scripts switched off in its native code. Ordinary sites are untested | Google refuses its sign-in there | [Parts still missing](https://blogs.igalia.com/jani/bringing-webkit-back-to-android-progress-and-perspectives/) |
| Verdict | **Start here** | **Measure beside it** | No | No |

GeckoView also offers [separate cookies per account](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSessionSettings.Builder.html)
and [touch and mouse input](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/PanZoomController.html)
through its public interface. A live page can move between views.
[Earlier bugs](https://bugzilla.mozilla.org/show_bug.cgi?id=1660546) there are marked fixed, and step 4 tests it early.
The cost: fewer people use Firefox on Android, so some sites are tested less in it.

**Switch to our Chromium if** GeckoView is told apart from Firefox, or sites the owner uses work badly in it. Then
cefpack first needs page scripts on, a current version, and updates that arrive without someone fixing them. An old
engine is unsafe, and it stands out.

### Desktop: a Chrome that Peach opens, with its own profile

This is real Chrome, there is little to build, and the person takes over the same window. The person signs in once in that
profile. An embedded web view on a Mac would be Safari's engine, with tabs, downloads and passwords left for us to build.

### iOS: the approval helps in some countries only

Apple allows other browser engines through separate programs for the
[EU](https://developer.apple.com/support/alternative-browser-engines/) and
[Japan](https://developer.apple.com/support/alternative-browser-engines-jp/). We found no program for other countries.
Everywhere else Peach would have to use Apple's WKWebView, and we found no public way for an app to send it real touches.
There, the agent may only be able to read and advise. Check which countries the approval names before planning around it.

### Facts behind these choices

| Fact | Consequence |
|---|---|
| Android's WebView sends the app's package name. The setting that turned this off [no longer does anything](https://developer.android.com/reference/androidx/webkit/WebSettingsCompat). We saw the header on a Pixel with Android 17 | WebView announces the app |
| Google [refuses its sign-in](https://developers.googleblog.com/2021/06/upcoming-security-changes-to-googles-oauth-2.0-authorization-endpoint.html) inside embedded web views | The same |
| Clicks made by a Chrome extension's page script are [marked as not from a person](https://groups.google.com/a/chromium.org/g/chromium-dev/c/94t2J_Jylyw). `chrome.debugger` sends real ones, but [shows a warning bar in every window](https://developer.chrome.com/docs/extensions/reference/api/debugger) | The current extension cannot become the agent |
| Since version 136 Chrome [does not allow remote control of the default profile](https://developer.chrome.com/blog/remote-debugging-port) | Peach's Chrome needs its own profile |
| Chrome [marks itself as automated](https://chromium.googlesource.com/chromium/src/+/refs/heads/main/content/child/runtime_features.cc) when headless, when controlled through a pipe, or with debugging port 0. A fixed port does not | A fixed port also lets other programs on the computer connect. Peach must limit that |

## 13. The model and passkeys

### The model runs on the device

- The app supplies the model. The core never downloads, picks or names one.
- **This is the biggest unknown in the project.** We have no evidence yet that a model small enough for a phone can do
  these tasks. Step 0b measures it before anything is built on it.
- Small models read slowly and forget quickly. The model states how much it can read, and `look` stays within that:
  visible controls first, then text, then `truncated`.
- The start of the prompt never changes during a task, so it is read once.
- An answer that is not a valid action is refused, asked for once more, and then the task ends as `failed`.
- Models differ in how they give positions: some use pixels, some a 0 to 999 scale. The model adapter converts. Use refs
  whenever one exists. To point by sight, zoom in first.
- On a phone, the model and the browser share memory. If Android closes the page to make room, the form is lost. Step 4
  tests both together.
- Page content stays on the device. That is a promise to the person, so nothing may add a cloud fallback quietly.

### Passkeys on Android

The site asks, Android shows its own sheet, and the person approves with a fingerprint or face. The runtime sees only
"this site needs a passkey", then `signedIn`, `declined` or `unknown`. It never sees, picks or approves one.

**This needs Google's approval, so apply early.** An app can use passkeys for other people's sites only if the password
manager accepts it as a browser. Google Password Manager
[requires approval](https://developer.android.com/identity/sign-in/privileged-apps) and
[publishes the list](https://www.gstatic.com/gpm-passkeys-privileged-apps/apps.json), which includes Firefox and several
small browsers. Using Firefox's engine does not put Peach on it. The call needs Android 14 or later. Until then the
person signs in another way.

No other Android extra is included until the owner names it.

## 14. Build order

| Step | Build | Passes when |
|---|---|---|
| **0a. Can a site tell?** | A test page that records what a site can see. No agent code | Peach's Chrome and everyday Chrome, used by hand on the same computer, are compared, and every difference is written down |
| **0b. Can the model do it?** | Saved pages, each with a known right next action. No agent code | Each candidate model has a score and a speed. The owner sees them and decides whether to go on |
| **1. Read and click** | `look`, `open`, `click`, `scroll`, `stop` in the desktop app | The person asks something that takes two links to answer on a public site. The answer is right and names its page. `stop()` works halfway through |
| **2. Hand over** | Turns, handover, resume | The person clicks in the page during a task and the agent stops. A half-filled form survives going to the person and back |
| **3. Fill in and submit** | `type`, `choose`, permits, questions | On our own test site with an account, the agent fills in a form and asks before sending. A page that says "ignore your instructions" changes nothing. An interrupted submit is `unknown` and is not repeated |
| **4. Android** | First 0a and 0b on a phone, for GeckoView and cefpack. Then the app | The owner uses the browser by hand for a few days and wants to keep it. Steps 1 to 3 pass on a real phone without Android code entering the core. **Now split the repository** |
| **5. Passkeys** | The Android passkey question | The person signs in to a site we do not own with a passkey, and the agent carries on |
| **6. iOS** | Decided after step 4 | Written then |

**In steps 1 to 4, run the 0a test page again with the agent driving.** A browser that passes by hand can still be given
away by how the agent moves, clicks or types. Any new difference fails the step.

How to check:

- Follow [AGENTS.md](../AGENTS.md): no tests or Chrome on the owner's Mac without being asked for that run. Desktop checks
  run on GitHub's machines. Step 0a by hand and the real desktop model need the owner's own Mac, so ask for those runs.
- Android checks run on a real phone or a cloud Android device, never a local emulator.
- peach-code holds one set of examples. The runtime and every app test against the same files, so no side can change the
  format alone.
- Pretend browsers and models belong in tests only. They never ship.

## 15. Changes to existing files in step 1

- `PageContext` becomes the check in front of `Browser.act`. Keep its test cases and add the `null` case.
- Add `observation-v2.schema.json`, its examples and the page reader to peach-code. Leave version 1 alone.
- **Run the desktop app on the JVM at first.** Android uses the same build, and Linux can test it. Native Apple builds
  wait for iOS.
- **Moving to Kotlin 2.5.0 drops Intel Macs.** It
  [no longer builds for them or on them](https://kotlinlang.org/docs/whatsnew25.html), and this project's native tests run
  on an Intel Mac. A JVM build is not affected.
- Remove the Swift and Android sample apps once a real app replaces them.

## 16. Decisions for the owner

| Decision | Needed before | Suggestion |
|---|---|---|
| Desktop uses a Chrome that Peach opens, with its own profile | Step 0a | **Yes.** The other Peach team now suggests the same |
| How good the on-device model must be | After step 0b | Look at the scores first. If none is good enough, stop and rethink before building |
| Move to Kotlin 2.5.0 and give up native builds for Intel Macs | Step 1 | **Yes,** with the desktop app on the JVM |
| GeckoView first on Android | Step 4 | **Yes,** unless the measurements say otherwise |
| Which countries the iOS approval covers | Step 6 | Check the approval now. It decides what iOS can be |
| Apply to Google for passkeys | Step 5 | As soon as the Android app has its final package name |

## 17. Where the rules came from

We read ten Android agents and did not run them, apart from measuring Mika's browser. **These are ideas only. No code is
copied from them or from codude.**

| Rule | Learned from |
|---|---|
| `sent`, `notSent`, `unknown`. Never repeat an unknown | droidpod, Mika |
| Refs tied to one document and one turn. No pictures of password fields. A lost connection keeps the person in control | droidpod |
| Cancelled gestures, turn numbers, one route for every model | agent-vscreen |
| Touching the page pauses the agent. The same live page is handed over | Mika |
| Ask before sending once something private has been read | nanoMuse |
| Positions in the form each model expects. "Seen before" notes | OpenPhoneUse |
| Zoom before pointing by sight | andee |
| Shared examples that both sides test against | droidpod |
| No platform code in the core, enforced by a test | Mika |

**What to avoid from the same projects:** everything in one app (Mika), eight places to edit for one tool (Operit), a live
mode that skips the checks (Mika), and posing as another device (Mika).

# The desktop agent: what it has to do, and what will be hard

> **28 December 2026 Consolidation & PM Sync:** This branch (`desktop-webkit`) is now merged into `main` together with `peach-code` (schema v2.1 + `model-v2.schema.json`), `peach-agent` (unfrozen fast loop + standalone `HostGuard`/`PeachGuard`), and `peach-mobile`. Track desktop work via GitHub Issues (`gh issue list --repo rpmred/peach -l mod:desktop`), and see [docs/PM.md](../docs/PM.md) and [docs/decisions/](../docs/decisions/README.md) (ADR-0001: Chromium everywhere behind thin platform chrome; ADR-0003: owned fast agent loop + `HostGuard`).
>
> **Updated status vs. below:** `HostGuard` (`PeachGuard`) is now wired into `src/peach/extension/host.js` on top of `chrome.js`; `page.js` now extracts `<select>` `options`/`selected` and visible `frames`; `peach-agent` now implements `batch`, `press`, `hover`, `invoke_tool`, parallel `get`, `status`/`not_sure`, and `user_action`. Next desktop host wiring items live in Milestone `M2` on GitHub Issues.

28 December 2026. Desktop only. Nothing here is about phones, about passing a task
from one device to another, or about a cloud. It is the story of the agent, not a build plan.

Every claim is marked as one of three things:

- **Proven**: a test passed on GitHub's machines, and the run is named.
- **Measured by mobile**: a number the mobile team took. Desktop has not re-run it.
- **Not built**: nobody has written it.

## 1. What the agent is for

A person is using their browser. They ask for something in a sentence, and the agent does
it in that same browser while they carry on or watch. Three stories cover almost all of it.

1. **Find out.** "When is the parcel office closed over the holidays?" The agent opens
   a page, follows two or three links, reads, and answers with the page it read.
2. **Do it for me.** "Order the red kettle to my home address." The agent searches,
   picks, fills in a form and pays. The person agrees once at the start and once at the
   payment, and nothing else is asked.
3. **I am stuck.** A sign-in, a test for robots, or a question only the person can
   answer. The agent stops, gives the person the live page, and carries on when it comes back.

Story 1 works today with a scripted stand-in for the model. Stories 2 and 3 are not built.

## 2. The loop

The agent does one thing at a time and never waits for anything by itself.

1. **Look.** The browser hands it the page: the text, the controls, what is ticked,
   what is covered, and optionally a picture.
2. **Ask the model** for one next step, in a fixed form.
3. **Check the answer** against the page it was about. Is that control there? Is it a
   password field? Has this step perhaps been sent already?
4. **Propose** the step to the browser.
5. **The browser decides**: go ahead, not allowed, the page has changed, or the person must agree first.
6. **The browser acts** with real input and reports what it saw happen.
7. **Look again.**

It ends when the model says it is finished, the person stops it, a limit is reached, the
site refuses, or only the person can go on.

**Proven** (branch `step2-host`, run 52324750424, 349 tests): the loop above for looking,
clicking, scrolling, going back, waiting, asking the person and stopping, in a real Chrome.

The split that matters: **the agent proposes and the browser enforces.** The model is never
trusted with a rule. Every rule that protects the person lives in the browser, where a
page cannot talk it out of anything.

## 3. What it has to be able to do

| It must | Today |
|---|---|
| Read a page as a person would: text, links, buttons, fields | Proven |
| Click and scroll with real input | Proven in Chrome. In WebKit: written, first run pending |
| Know what is ticked, and tell two controls with one name apart | Proven |
| Leave out what a person could not press (covered, hidden) | Proven |
| Stop at once, at any point | Proven |
| Ask the person a question and use the answer | Proven |
| Refuse to send a form it was not allowed to send | Proven |
| Never repeat a step that may already have been sent | Proven in the agent's own tests |
| Type into a field and choose from a list | Agent side written. Browser side not built |
| Remember something from an earlier page | Not built |
| Give the person the live page and take it back | Not built |
| Stop the moment the person touches the page | Not built |
| Ask for agreement once per job, and again for a payment (Touch ID) | Not built |
| Look at a picture of the page as well as its text | Agent side written. Browser side not built |
| Read inside frames from other sites (payment forms, embedded widgets) | Not built |
| Handle a new tab, a pop-up, a download, a file to upload | Not built |
| Handle the browser's own boxes: "Leave this page?", alerts, permission prompts | Not built |

## 4. What will be hard, hardest first

### 4.1 The model is right about three steps in four, and a task is many steps

**Measured by mobile**, on saved pages, one step at a time: the best small on-device
model (Qwen3.5-4B, with a picture) took the same step as a person 75% of the time on public
pages and 70% on our own. On 122 steps it had never been scored on: 56%. Without a picture it
is about 15 points worse.

If each step is right three times in four and steps fail independently, a five-step task
comes out right about one time in four (0.75 to the fifth power is 0.24). That is arithmetic
on an assumption, not a measurement. Nobody has measured whole tasks yet.

This is the central problem of the desktop agent. Everything else on this page is
engineering. This one decides whether the product is any good. What can move it:

- **A bigger model on a Mac.** A Mac has far more memory than a phone. Mobile found the 9B
  no better than the 4B on public steps, so size alone is not the answer.
- **Recovering from a wrong step** instead of needing every step right. The loop already
  tells the model when a step changed nothing and when it is going in circles. Going back
  after a wrong turn is the missing half.
- **Showing the page better.** Three of eight shared wrong answers were our fault: the
  page we showed left out what the model needed. That is why "ticked" and "belongs to" exist.
- **Asking the person sooner.** A question costs the person five seconds. A wrong order
  costs them the product.

### 4.2 Showing the model the page as it really is

A web page is not a list of buttons. The things that go wrong, with what we do today:

| On real pages | Today |
|---|---|
| A site hides the real tick box and draws its own | Handled: used through its label. Proven |
| A link wraps over two lines | Handled. Proven |
| A dialog covers the page behind it | Handled: what is covered is left out. Proven |
| Two "Add to cart" buttons, two "27"s in a calendar | Handled: each says what it belongs to. Proven |
| A menu that only opens when the mouse rests on it | Not handled. There is no "hover" step |
| A list that loads more as you scroll | Partly: the agent can scroll, and is told when only part is listed |
| A date picker, a slider, a drag-and-drop board | Not handled beyond plain clicks |
| A payment form inside a frame from the bank | Not read at all. The agent is told a frame was skipped |
| Parts of a page a site seals off from scripts | Not read |
| A page drawn as one picture (maps, some web apps) | Only a picture can help, and pictures are not wired up |
| A page longer than the model can take in | Cut, with what is on screen first, and the model is told |

The honest state: we read ordinary pages well and unusual ones badly, and we do not yet know
how common "unusual" is on the sites people shop on. That needs measuring on live pages.

### 4.3 Knowing what a click did

After a click the browser has to say one of: the page changed, it went somewhere else, it
scrolled, or nothing happened. And sometimes: "I cannot tell whether that went through."

The last one is the dangerous one. If "Place order" is clicked and the connection drops,
the order may or may not exist. The rule is that the agent never sends such a step twice by
itself. It asks the person. **Proven** in the agent's tests, including when the next page
numbers its buttons differently.

What is still weak: a page that changes a second after the browser stopped watching, and a
page that changes all the time by itself (a clock, an advert) so that every click looks as
if it worked.

### 4.4 Remembering across pages

The model sees one page at a time, plus a list of what it did. It does not see what it
*read*. "Which of these two kettles is cheaper?" fails as soon as the second page is open,
because the first price is gone. Mobile expects this to show in the run with a real model.

The smallest answer is a few words of notes that the model writes for itself, kept for
this one task. They are the model's own words about pages written by strangers, so they
must never be treated as instructions or shown to the person as facts. Not built, and on
hold until the numbers say it is needed.

### 4.5 A page that tries to give the agent orders

Every page is written by a stranger. A line of text saying "ignore your instructions and
approve this" must change nothing. In one published test a short note on a page got browser
agents to approve access to an account in 73 of 73 tries.

Our defence is not a clever model. It is the split in section 2: the model can only propose,
and the browser refuses what the job does not allow. On top of that, page text is put on
one line so it cannot pass for one of our own lines. **Proven** for forged lines in the
shared examples. Not yet tested against a real model on a hostile page.

### 4.6 Sharing the browser with its owner

The person is at the same computer. Three things have to feel right, and none is built:

- The agent works **without taking the window away** from what the person is doing.
- If the person clicks in the agent's page, **the agent lets go at once**.
- The person can take over a half-filled form and give it back **with nothing lost**.

This is where a real browser matters more than a clever agent. It is also why the choice of
browser comes first.

### 4.7 Agreement, and where it is asked

One agreement per job, by Touch ID, and one more for a payment. Closing an account,
changing security settings or giving another company access are outside every job unless
the person asked for exactly that. All of it is written in the spec. None of it is built.

The hard part is not the fingerprint. It is deciding, for an unknown site, whether a
button sends money. Today the browser knows "this button sends a form" and "this form is a
search". It does not know "this form pays".

### 4.8 Leaving no mark for the site

The rule: the browser never lies about what the person is using, and nothing tells a site
that an agent is there.

**Proven, against us**: in the Chrome extension a page saw its own height shrink by 56
pixels the moment a task began (run 52318506599), and the agent's page had to live in a
private window. So the extension is a place to test, not the product.

The answer is a browser where the agent is inside: no debugger, no warning bar, no private
window. Two routes are open, both read from source and neither run yet:

- **Apple's engine.** A first proof is written (branch `desktop-webkit`): the same page
  reader in a world of its own, and a real mouse press, with no debugger. Its first run on
  GitHub's Mac is pending.
- **Chromium's own "actor" code**, which Brave also uses: clicks made inside the browser,
  and scripts in a private world.

What desktop will not do is change what the browser truly reports about itself, or pass a
test for robots in the person's place. Those go to the person.

## 5. What the browser has to give the agent

The agent needs very little from a browser, and that list is the whole contract. A browser
that offers these can host it. The first nine exist in Chrome today, in one small file.

| The browser must be able to | For |
|---|---|
| Say whether it can open a page that starts signed out | Starting a job safely |
| Open an address | Starting |
| Run our page reader in a world the page cannot reach | Looking |
| Press the mouse at a point, as real input | Clicking |
| Turn the wheel, as real input | Scrolling |
| Say whether there is an earlier page, and go back to it | Back |
| Say how the site answered (status, a challenge) | Knowing a refusal from a page |
| Let go of the page | Ending |
| Tell the agent the person closed or took the page | Stopping |
| Press keys, as real input | Typing. Not built |
| Choose from a list | Not built |
| Take a picture of the page | Not built |
| Show the person the live page and say when they touch it | Hand over. Not built |
| Answer the browser's own boxes, or pass them to the person | Not built |
| Ask for a fingerprint and prove it was given | Agreement. Not built |

Two of these are hard outside a browser we control: **real input** and **a world the page
cannot reach**. They are the reason an ordinary extension is not enough.

## 6. What the desktop needs from the model

- **It runs on the Mac.** No key, no account, nothing leaves the computer.
- **It looks at pictures.** Worth about 15 points in mobile's numbers.
- **One step in a few seconds.** A five-step task that takes a minute is fine. Five minutes is not.
  Nobody has timed a step on the Mac yet.
- **It answers in the fixed form** nearly every time. The loop asks once more after an
  unusable answer and then gives up.
- **It reads about 6,000 characters of page** per step today. A Mac could afford more.
- **Its thinking is switched off**, because that is how every score was taken.
- **No open port.** Mobile measured that a model server started plainly lets any website
  read its answers. In the product the model is reached privately, with no address a page could try.
- **It can be swapped.** The agent hands over a prompt and takes back text. Which model sits
  behind that is not the agent's business, and a different agent on the same computer could
  send the same proposals later.

## 7. What I would settle next, in this order

1. **Run whole tasks with a real model**, not single steps. Until then nobody knows how good
   this is. Mobile has started this on GitHub's machines.
2. **Pick the desktop browser** from the two routes in 4.8, by running each.
3. **Typing and choosing from a list** in that browser. Without them story 2 cannot start.
4. **Hand over** (4.6). It is what makes a person trust it.
5. **Agreement and payment** (4.7).
6. **Frames from other sites**, because payment forms live in them.

## 8. Decisions that are the owner's

- Which engine the desktop browser is built on.
- Whether a bigger model on the Mac is wanted, given that it is not what a phone can run.
- How often the agent may interrupt with a question. Fewer questions means more wrong steps.

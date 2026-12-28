// The desktop host of spec v2 for step 2: observe, open, click, scroll, back, wait and stop.
// It drives one page through chrome.debugger, which only this extension can use. It reads
// with a script in a world of its own and acts with real mouse and wheel input.
import {PeachAgent} from "./peach-agent.mjs";
import {collect, locate, watch, watched} from "./page.js";

const ACTIONS = ["click", "scroll", "back", "wait"];
const sleep = ms => new Promise(done => setTimeout(done, ms));

export class Session {
  /** `show(kind, data)` tells the panel what happened. Nothing else leaves this class. */
  constructor({model, helper, show, limit = 6000, steps = 15, minutes = 5}) {
    Object.assign(this, {model, helper, show, limit, steps, minutes});
    this.agent = new PeachAgent(limit, false);
    this.id = "k-" + Date.now().toString(36);
    this.aborter = new AbortController();
    this.looks = 0;
    this.addresses = new Map();
    this.onEvent = this.onEvent.bind(this);
    this.onDetach = this.onDetach.bind(this);
  }

  start(text) {
    chrome.debugger.onEvent.addListener(this.onEvent);
    chrome.debugger.onDetach.addListener(this.onDetach);
    this.timer = setTimeout(() => this.feed({type: "stop", task: this.id, reason: "limit"}), this.minutes * 60000);
    this.feed({
      type: "hello", spec: 2, host: "peach-desktop extension " + chrome.runtime.getManifest().version,
      actions: ACTIONS, background: true, handoff: "none", get: false, scan: "none", picture: false,
      adaptation: false, presence: "none", passkeys: false, helper: !!this.helper
    });
    this.feed({type: "task", id: this.id, text, limits: {steps: this.steps, minutes: this.minutes}});
  }

  stop() {
    this.feed({type: "stop", task: this.id, reason: "person"});
  }

  reply(to, answer, text) {
    this.feed(answer === "text" ? {type: "reply", to, answer, text} : {type: "reply", to, answer});
  }

  /** Give the agent one event and carry out whatever it sends back. The agent never waits. */
  feed(event) {
    if (this.over) return;
    for (const raw of this.agent.on(JSON.stringify(event))) {
      const message = JSON.parse(raw);
      const work = {observe: this.observe, askModel: this.askModel, open: this.open, proposal: this.propose}[message.type];
      if (work) work.call(this, message).catch(error => this.fail(error));
      else if (message.type === "finished") this.finish(message);
      else this.show(message.type, message);
    }
  }

  finish(message) {
    const from = (message.from ?? []).map(id => this.addresses.get(id)).filter(Boolean);
    this.end();
    this.show("finished", {...message, addresses: from});
  }

  /** Something on the host's side broke. The task ends here, and the panel says why. */
  fail(error) {
    if (this.over) return;
    this.end();
    this.show("broken", {text: String(error?.message ?? error)});
  }

  end() {
    this.over = true;
    clearTimeout(this.timer);
    this.aborter.abort();
    chrome.debugger.onEvent.removeListener(this.onEvent);
    chrome.debugger.onDetach.removeListener(this.onDetach);
    const surface = this.surface ?? this.opening;
    if (surface) chrome.debugger.detach({tabId: surface.tabId}).catch(() => {});
  }

  onEvent(source, method, params) {
    const surface = this.surface ?? this.opening;
    if (source.tabId !== surface?.tabId || method !== "Network.responseReceived") return;
    if (params.type !== "Document" || params.frameId !== surface.frame) return;
    surface.status = params.response.status;
    surface.challenge = Object.entries(params.response.headers)
      .some(([name, value]) => name.toLowerCase() === "cf-mitigated" && value === "challenge");
  }

  // The person closed the page, or pressed Cancel on Chrome's bar. Either way they stopped it.
  onDetach(source) {
    if (source.tabId !== (this.surface ?? this.opening)?.tabId || this.over) return;
    this.surface = this.opening = null;
    this.stop();
  }

  command(surface, method, params = {}) {
    return chrome.debugger.sendCommand({tabId: surface.tabId}, method, params);
  }

  /** A fresh world in the page that the page's own scripts cannot see into. */
  async world(surface) {
    const made = await this.command(surface, "Page.createIsolatedWorld", {frameId: surface.frame});
    return made.executionContextId;
  }

  async run(surface, world, fn, ...args) {
    const answer = await this.command(surface, "Runtime.evaluate", {
      expression: `(${fn})(${args.map(arg => JSON.stringify(arg)).join(",")})`,
      contextId: world, returnByValue: true
    });
    if (answer.exceptionDetails) throw Error(answer.exceptionDetails.exception?.description ?? "The page script failed");
    return answer.result.value;
  }

  /** Wait until the page has loaded, for at most `most` milliseconds. */
  async loaded(surface, most = 15000) {
    for (const end = Date.now() + most; Date.now() < end && !this.over; await sleep(200)) {
      try {
        if (await this.run(surface, await this.world(surface), () => document.readyState) === "complete") return true;
      } catch {
        // The page is between two documents. Look again.
      }
    }
    return false;
  }

  async open(message) {
    const decide = decision => this.feed({type: "decision", proposal: message.id, decision});
    // The agent's pages start signed out, so they live in a private window.
    if (this.surface || !(await chrome.extension.isAllowedIncognitoAccess())) return decide("unavailable");
    decide("ready");
    const failed = () => this.feed({type: "receipt", proposal: message.id, result: "failed", effect: "none"});
    const made = await chrome.windows.create({incognito: true, focused: false, url: "about:blank"});
    const surface = this.opening = {id: "s-1", tabId: made.tabs[0].id, status: 0, challenge: false, asked: message.url};
    await chrome.debugger.attach({tabId: surface.tabId}, "1.3");
    surface.frame = (await this.command(surface, "Page.getFrameTree")).frameTree.frame.id;
    await this.command(surface, "Network.enable");
    const visit = await this.command(surface, "Page.navigate", {url: message.url});
    if (visit.errorText) {
      this.show("note", {text: `${message.url} could not be opened: ${visit.errorText}`});
      return failed();
    }
    await this.loaded(surface);
    if (this.over) return;
    this.surface = surface;
    this.opening = null;
    this.feed({type: "surface", surface: surface.id, owner: "agent", visible: true});
    this.feed({type: "receipt", proposal: message.id, result: "applied", effect: "navigated"});
  }

  async observe(message) {
    const surface = this.surface;
    if (message.surface !== surface?.id) return;
    const id = "o-" + ++this.looks;
    let seen, world;
    for (let tries = 0; !seen; tries++) {
      try {
        world = await this.world(surface);
        seen = await this.run(surface, world, collect, id);
      } catch (error) {
        if (tries === 4 || this.over) throw error;
        await sleep(400);
      }
    }
    const web = /^https?:\/\//.test(seen.url);
    const status = surface.status || seen.status;
    const barrier = !web ? {kind: "unknown"} : surface.challenge ? {kind: "challenge"}
      // A page that is not there is a wrong turn, not a refusal: the job goes on from another page.
      : status === 404 || status === 410 ? {kind: "missing", status}
      : status >= 400 ? {kind: "denied", status} : seen.captcha ? {kind: "captcha"} : {kind: "none"};
    this.page = {id, world, elements: seen.elements, search: new Set(seen.search), width: seen.width, height: seen.height};
    this.addresses.set(id, web ? seen.url : surface.asked);
    this.feed({
      type: "observation", spec: 2, id, surface: surface.id, url: web ? seen.url.slice(0, 4096) : surface.asked,
      title: seen.title, load: !web ? "failed" : seen.ready === "complete" ? "settled" : "loading", barrier,
      text: web ? seen.text : [], elements: web ? seen.elements : [], boxes: web ? seen.boxes : {},
      complete: seen.complete
    });
  }

  /** The decision of section 7 for a page that is signed out and has no grant (section 8a). */
  async decide(message, surface, page) {
    if (!surface || !page || message.observation !== page.id) return {decision: "stale"};
    if (!ACTIONS.includes(message.action)) return {decision: "unavailable"};
    const control = page.elements.find(element => element.ref === message.ref);
    if (message.action === "click") {
      // Without a picture there are no points to click, and a switched-off control does nothing.
      if (!control?.enabled) return {decision: "unavailable"};
      // Clicking and searching are free. Any other form sends data, which needs a job that allows it.
      if (control.submits === "yes" && !page.search.has(control.ref)) return {decision: "denied", control};
    }
    if (message.action === "back") {
      const history = await this.command(surface, "Page.getNavigationHistory");
      // The window's own first, empty page is not a page of the job to go back to.
      const before = history.entries[history.currentIndex - 1];
      if (!before || !/^https?:/.test(before.url)) return {decision: "unavailable"};
      return {decision: "ready", back: before.id};
    }
    return {decision: "ready", control};
  }

  async propose(message) {
    const surface = this.surface, page = this.page;
    const answer = await this.decide(message, surface, page).catch(() => ({decision: "stale"}));
    const name = answer.control ? ` "${answer.control.name}"` : message.by ? ` ${message.by}` : "";
    const say = extra => this.show("step", {text: message.action + name + extra});
    const decide = decision => this.feed({type: "decision", proposal: message.id, decision});
    if (answer.decision !== "ready") {
      say(answer.decision === "denied" ? ": not allowed, because it sends a form" : ": not possible on this page");
      return decide(answer.decision);
    }
    let spot;
    try {
      if (message.action === "scroll") await this.run(surface, page.world, watch);
      if (message.ref) spot = await this.run(surface, page.world, locate, page.id, message.ref);
      if (message.action !== "scroll") await this.run(surface, page.world, watch);
    } catch {
      spot = {gone: "stale"};
    }
    if (spot?.gone) {
      say(": the page had changed");
      return decide(spot.gone === "covered" ? "unavailable" : spot.gone);
    }
    decide("ready");
    this.page = null;
    const receipt = (result, effect) => this.feed({type: "receipt", proposal: message.id, result, effect});
    let sent = false;
    try {
      if (message.action === "click") {
        const mouse = {x: spot.x, y: spot.y, button: "left", clickCount: 1};
        await this.command(surface, "Input.dispatchMouseEvent", {type: "mouseMoved", x: spot.x, y: spot.y});
        sent = true;
        await this.command(surface, "Input.dispatchMouseEvent", {type: "mousePressed", ...mouse});
        await this.command(surface, "Input.dispatchMouseEvent", {type: "mouseReleased", ...mouse});
      } else if (message.action === "scroll" && message.by) {
        sent = true;
        await this.command(surface, "Input.dispatchMouseEvent", {
          type: "mouseWheel", x: page.width / 2, y: page.height / 2, deltaX: 0,
          deltaY: (message.by === "page" ? 0.8 : -0.8) * page.height
        });
      } else if (message.action === "back") {
        sent = true;
        await this.command(surface, "Page.navigateToHistoryEntry", {entryId: answer.back});
      } else if (message.action === "wait") {
        if (message.for === "settled") await this.loaded(surface, 10000);
        else await sleep(message.for);
      }
    } catch (error) {
      say(": " + (error?.message ?? error));
      // Once input has gone out, the host cannot promise that it did not reach the page.
      return receipt(sent ? "outcome_unknown" : "failed", "none");
    }
    const effect = await this.effect(surface, page.world, message.action);
    if (this.over) return;
    say("");
    receipt("applied", effect);
  }

  /** What the host saw happen after acting: navigated, changed, scrolled or none. */
  async effect(surface, world, action) {
    let seen = {changes: 0, moved: false};
    for (const start = Date.now(); Date.now() - start < 4000 && !this.over;) {
      await sleep(150);
      try {
        // A page kept by the browser for the back button may never answer, so do not wait for long.
        seen = await Promise.race([
          this.run(surface, world, watched),
          sleep(3000).then(() => Promise.reject(Error("no answer")))
        ]);
      } catch {
        // The world the host was watching from is gone, so the page is another document now.
        await this.loaded(surface);
        return "navigated";
      }
      if (seen.elsewhere) return "navigated";
      if (Date.now() - start > 700 && seen.quiet > 400 && seen.ready === "complete") break;
    }
    if (action === "scroll" && seen.moved) return "scrolled";
    return seen.changes ? "changed" : seen.moved ? "scrolled" : "none";
  }

  async askModel(message) {
    // The agent marks what it is unsure of. That goes to the stronger model, if the person set one.
    const model = message.helper && this.helper ? this.helper : this.model;
    if (model === this.helper) this.show("note", {text: message.review ? "Checking the answer with the stronger model." : "Asking the stronger model."});
    const answer = await fetch(model.address + "/chat/completions", {
      method: "POST", signal: this.aborter.signal, headers: {"Content-Type": "application/json", ...bearer(model.key)},
      body: JSON.stringify({
        // A model that reasons before it answers spends words on that first, so the stronger one gets more room.
        model: model.name, temperature: 0, max_tokens: model === this.helper ? 4096 : 1024,
        messages: [{role: "system", content: message.rules}, {role: "user", content: message.prompt}]
      })
    }).catch(error => {
      throw Error(`The model at ${model.address} did not answer: ${error.message}`);
    });
    if (!answer.ok) throw Error(`The model at ${model.address} answered HTTP ${answer.status}`);
    const text = (await answer.json()).choices?.[0]?.message?.content;
    if (typeof text !== "string") throw Error("The model's answer held no text");
    this.feed({type: "modelAnswer", observation: message.observation, text});
  }
}

// The model's server should ask for a key, so that no web page can use it.
const bearer = key => key ? {Authorization: "Bearer " + key} : {};

/** The names of the models that the server at this address offers. */
export async function models(address, key) {
  const answer = await fetch(address + "/models", {headers: bearer(key)});
  if (!answer.ok) throw Error("HTTP " + answer.status);
  return ((await answer.json()).data ?? []).map(model => model.id).filter(id => typeof id === "string");
}

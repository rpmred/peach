// The desktop host of spec v2: observe, open, click, type, select, press, hover, scroll, back, wait and stop.
// Nothing here is tied to one browser: the page it drives comes from an adapter such as chrome.js,
// and every proposal is checked by the shared PeachGuard from peach-agent.
import {PeachAgent, PeachGuard} from "./peach-agent.mjs";
import {choose, collect, focus, holds, leads, locate, watch, watched} from "./page.js";
import {ChromePage} from "./chrome.js";

const ACTIONS = ["click", "type", "select", "press", "hover", "scroll", "back", "wait", "batch"];
// This host presses the control a ref names. It has no picture, so it is given no points.
const NEEDS_REF = ["click", "type", "select", "hover"];
const sleep = ms => new Promise(done => setTimeout(done, ms));

export class Session {
  /** `show(kind, data)` tells the panel what happened. Nothing else leaves this class. */
  constructor({model, helper, show, Page = ChromePage, limit = 6000, steps = 15, minutes = 5}) {
    Object.assign(this, {model, helper, show, Page, limit, steps, minutes});
    this.agent = new PeachAgent(limit, false);
    this.guard = new PeachGuard();
    this.id = "k-" + Date.now().toString(36);
    this.aborter = new AbortController();
    this.looks = 0;
    this.addresses = new Map();
  }

  start(text) {
    this.written = text;
    this.timer = setTimeout(() => this.feed({type: "stop", task: this.id, reason: "limit"}), this.minutes * 60000);
    this.feed({
      type: "hello", spec: 2, host: "peach-desktop, " + this.Page.label,
      actions: ACTIONS, background: true, handoff: "none", get: true, parallel_get: 4, scan: "none", picture: false,
      adaptation: false, presence: "none", passkeys: false, helper: !!this.helper
    });
    this.feed({type: "task", id: this.id, text, limits: {steps: this.steps, minutes: this.minutes}});
  }

  stop() {
    this.feed({type: "stop", task: this.id, reason: "person"});
  }

  reply(to, answer, text) {
    if (answer === "text") this.written += "\n" + text;
    this.feed(answer === "text" ? {type: "reply", to, answer, text} : {type: "reply", to, answer});
  }

  /** Give the agent one event and carry out whatever it sends back. The agent never waits. */
  feed(event) {
    if (this.over) return;
    for (const raw of this.agent.on(JSON.stringify(event))) {
      const message = JSON.parse(raw);
      const work = {observe: this.observe, askModel: this.askModel, open: this.open, proposal: this.propose, get: this.get}[message.type];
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
    this.page_?.close();
  }

  /** Wait until the page has loaded, for at most `most` milliseconds. */
  async loaded(surface, most = 15000) {
    for (const end = Date.now() + most; Date.now() < end && !this.over; await sleep(200)) {
      try {
        if (await surface.page.run(await surface.page.world(), () => document.readyState) === "complete") return true;
      } catch {
        // The page is between two documents. Look again.
      }
    }
    return false;
  }

  async open(message) {
    const decide = decision => this.feed({type: "decision", proposal: message.id, decision});
    // The agent's pages start signed out. A browser that cannot give it such a page opens none.
    if (this.page_ || !(await this.Page.canOpen())) return decide("unavailable");
    // The router and other devices at home open only if the person wrote their address.
    const {host} = new URL(message.url);
    const allowed = JSON.parse(this.guard.address(message.url, this.written.includes(host)));
    if (allowed.decision !== "ready") {
      this.show("note", {text: `${message.url} was not opened. ${allowed.reason}`});
      return decide(allowed.decision);
    }
    decide("ready");
    // The person closing the page, or taking it away from the host, stops the task.
    const page = this.page_ = new this.Page(() => this.stop());
    const surface = {id: "s-1", page, asked: message.url};
    const refused = await page.open(message.url);
    if (refused) {
      this.show("note", {text: `${message.url} could not be opened: ${refused}`});
      return this.feed({type: "receipt", proposal: message.id, result: "failed", effect: "none"});
    }
    await this.loaded(surface);
    if (this.over) return;
    this.surface = surface;
    this.feed({type: "surface", surface: surface.id, owner: "agent", visible: true});
    this.feed({type: "receipt", proposal: message.id, result: "applied", effect: "navigated"});
  }

  /**
   * Read a page without going there: it opens behind the agent's page, in the same private
   * window, is read once and closed. Several are read at the same time.
   */
  async get(message) {
    const main = this.page_, page = this.page;
    const here = this.addresses.get(page?.id) ?? this.surface?.asked ?? "http://unknown.invalid/";
    const result = more => this.feed({type: "get_result", id: message.id, url: here, adjustments: [], ...more});
    let url = message.url, name = message.url;
    if (!url) {
      // The address is the link's own, looked up in the page. The agent never writes one.
      if (!main || !page || message.observation !== page.id) return result({outcome: "failed"});
      const link = await main.run(page.world, leads, page.id, message.ref).catch(() => ({gone: "stale"}));
      if (link.gone) return result({outcome: "failed"});
      url = link.url.slice(0, 4096);
      name = `"${page.elements.find(element => element.ref === message.ref)?.name ?? ""}"`;
    }
    const allowed = at => JSON.parse(this.guard.address(at, this.written.includes(new URL(at).host))).decision === "ready";
    if (!main || !allowed(url)) {
      this.show("step", {text: `get ${name}: not allowed`});
      return result({url, outcome: "denied"});
    }
    const reader = new this.Page(() => {});
    try {
      if (await reader.open(url, main)) return result({url, outcome: "failed"});
      await this.loaded({page: reader});
      if (this.over) return;
      const seen = await reader.run(await reader.world(), collect, "g-" + message.id);
      const status = reader.response.status || seen.status;
      const transport = status >= 100 && status <= 599 ? {transport: {status}} : {};
      // The page may have sent the reader on to another address. That one is judged too.
      if (!/^https?:\/\//.test(seen.url) || !allowed(seen.url)) return result({url, outcome: "denied", ...transport});
      const outcome = reader.response.challenge ? "challenge" : seen.captcha ? "captcha" : status >= 400 ? "denied" : "usable";
      this.show("step", {text: `get ${name}`});
      result({
        url: seen.url.slice(0, 4096), outcome, ...transport, title: seen.title.slice(0, 500),
        ...(outcome === "usable" ? {text: seen.text.map(block => (block.level ? "#".repeat(block.level) + " " : "") + block.text).join("\n").slice(0, 8000)} : {})
      });
    } catch (error) {
      if (this.over) return;
      this.show("step", {text: `get ${name}: ${error?.message ?? error}`});
      result({url, outcome: "failed"});
    } finally {
      await reader.shut();
    }
  }

  async observe(message) {
    const surface = this.surface;
    if (message.surface !== surface?.id) return;
    const id = "o-" + ++this.looks;
    let seen, world;
    for (let tries = 0; !seen; tries++) {
      try {
        world = await surface.page.world();
        seen = await surface.page.run(world, collect, id);
      } catch (error) {
        if (tries === 4 || this.over) throw error;
        await sleep(400);
      }
    }
    const web = /^https?:\/\//.test(seen.url);
    const status = surface.page.response.status || seen.status;
    const barrier = !web ? {kind: "unknown"} : surface.page.response.challenge ? {kind: "challenge"}
      // A page that is not there is a wrong turn, not a refusal: the job goes on from another page.
      : status === 404 || status === 410 ? {kind: "missing", status}
      : status >= 400 ? {kind: "denied", status} : seen.captcha ? {kind: "captcha"} : {kind: "none"};
    const observation = {
      type: "observation", spec: 2, id, surface: surface.id, url: web ? seen.url.slice(0, 4096) : surface.asked,
      title: seen.title, load: !web ? "failed" : seen.ready === "complete" ? "settled" : "loading", barrier,
      text: web ? seen.text : [], elements: web ? seen.elements : [], boxes: web ? seen.boxes : {},
      ...(web && seen.frames?.length ? {frames: seen.frames} : {}),
      complete: seen.complete
    };
    this.page = {
      id, world, elements: seen.elements, search: new Set(seen.search),
      width: seen.width, height: seen.height, observationJson: JSON.stringify(observation)
    };
    this.addresses.set(id, web ? seen.url : surface.asked);
    this.feed(observation);
  }

  /** The decision of section 7 enforced through the shared PeachGuard. */
  async decide(message, surface, page) {
    if (!surface || !page || message.observation !== page.id) return {decision: "stale"};
    const control = page.elements.find(element => element.ref === message.ref);
    const checked = JSON.parse(this.guard.evaluate(
      JSON.stringify(message), page.observationJson, ACTIONS, null, [...page.search]
    ));
    const parts = message.action === "batch" ? message.steps : [message];
    if (checked.decision === "ready" && parts.some(part => NEEDS_REF.includes(part.action) && !part.ref)) return {decision: "unavailable"};
    if (checked.decision !== "ready") {
      // This host cannot confirm a step yet and says so in `hello`, so what needs that is refused.
      const mapped = checked.decision === "needs_presence" || checked.decision === "needs_approval" ? "denied" : checked.decision;
      return {decision: mapped, control, reason: checked.reason};
    }
    if (message.action === "back") {
      const back = await surface.page.earlier();
      return back === undefined ? {decision: "unavailable"} : {decision: "ready", back};
    }
    return {decision: "ready", control};
  }

  /** A step as the panel shows it. */
  worded(step, page) {
    const control = page?.elements.find(element => element.ref === step.ref);
    return step.action + (control ? ` "${control.name}"` : step.by ? ` ${step.by}` : "") +
      (step.action === "press" ? ` ${step.key === " " ? "Space" : step.key}` : step.action === "select" ? `: ${step.option}`
        : step.action === "type" ? `: ${step.text}` : "");
  }

  /** Find a step's control again, as it is now, and start noting what changes. */
  async aim(step, surface, page) {
    try {
      let spot;
      if (step.action === "scroll") await surface.page.run(page.world, watch);
      // A list the browser draws and a key for a control need no point: the control is found again by its ref.
      if (step.ref && step.action === "press") spot = await surface.page.run(page.world, focus, page.id, step.ref);
      else if (step.ref && step.action !== "select") spot = await surface.page.run(page.world, locate, page.id, step.ref);
      if (step.action !== "scroll") await surface.page.run(page.world, watch);
      return spot ?? {};
    } catch {
      return {gone: "stale"};
    }
  }

  /** Carry out one step at the place aim() found. Returns what a receipt says of it. */
  async act(step, spot, surface, page, back) {
    let sent = false;
    try {
      if (step.action === "click") {
        sent = true;
        await surface.page.press(spot.x, spot.y);
      } else if (step.action === "type") {
        // A real press puts the keyboard in the field, then real keys.
        sent = true;
        await surface.page.press(spot.x, spot.y);
        if (step.clear) await surface.page.empty();
        await surface.page.text(step.text);
      } else if (step.action === "select") {
        const chosen = await surface.page.run(page.world, choose, page.id, step.ref, step.option);
        if (chosen.gone) throw Error("the list has no such option");
        sent = true;
        if (!chosen.chosen) throw Error("the option did not stay chosen");
      } else if (step.action === "press") {
        sent = true;
        await surface.page.key(step.key, step.modifiers ?? []);
      } else if (step.action === "hover") {
        sent = true;
        await surface.page.hover(spot.x, spot.y);
      } else if (step.action === "scroll" && step.by) {
        sent = true;
        await surface.page.wheel(page.width / 2, page.height / 2, (step.by === "page" ? 0.8 : -0.8) * page.height);
      } else if (step.action === "back") {
        sent = true;
        await surface.page.back(back);
      } else if (step.action === "wait") {
        if (step.for === "settled") await this.loaded(surface, 10000);
        else await sleep(step.for);
      }
    } catch (error) {
      // Once input has gone out, the host cannot promise that it did not reach the page.
      return {result: sent ? "outcome_unknown" : "failed", effect: "none", error: String(error?.message ?? error)};
    }
    let effect = await this.effect(surface, page.world, step.action);
    const done = {result: "applied", effect};
    if (step.action === "type" && effect !== "navigated") {
      // Whether the field now holds what was meant. A page may rewrite what is typed, and then it does not.
      const held = await surface.page.run(page.world, holds, page.id, step.ref).catch(() => ({gone: "stale"}));
      if (!held.gone) {
        done.matches = step.clear ? held.value === step.text : held.value.endsWith(step.text);
        // A field's value is not something the watcher sees, so a field that took the text did change.
        if (done.matches && effect === "none") done.effect = "changed";
      }
    }
    if (step.action === "select" && effect === "none") done.effect = "changed";
    return done;
  }

  async propose(message) {
    const surface = this.surface, page = this.page;
    const answer = await this.decide(message, surface, page).catch(() => ({decision: "stale"}));
    const steps = message.action === "batch" ? message.steps : [message];
    const say = (step, extra) => this.show("step", {text: this.worded(step, page) + extra});
    const decide = decision => this.feed({type: "decision", proposal: message.id, decision});
    if (answer.decision !== "ready") {
      // One step of several was refused, so none of them is taken.
      const lead = message.action === "batch" ? {action: `${steps.length} steps together`} : message;
      say(lead, answer.decision === "denied" ? `: not allowed. ${answer.reason}` : ": not possible on this page");
      return decide(answer.decision);
    }
    let spot = await this.aim(steps[0], surface, page);
    if (spot.gone) {
      say(steps[0], ": the page had changed");
      return decide(spot.gone === "covered" ? "unavailable" : spot.gone);
    }
    decide("ready");
    this.page = null;
    const receipt = (result, effect, more = {}) => {
      const payload = {type: "receipt", proposal: message.id, result, effect, ...more};
      if (page?.observationJson) {
        this.guard.recordReceipt(JSON.stringify(message), page.observationJson, JSON.stringify(payload), null);
      }
      this.feed(payload);
    };
    if (message.action !== "batch") {
      const {error, ...done} = await this.act(message, spot, surface, page, answer.back);
      if (this.over) return;
      say(message, error ? ": " + error : "");
      const {result, effect, ...more} = done;
      return receipt(result, effect, more);
    }
    // Several steps in one turn. Each control is found again just before its step, as the page
    // is then: a step whose control has gone or changed its name ends the batch there.
    const taken = [];
    for (const [index, step] of steps.entries()) {
      if (index) spot = await this.aim(step, surface, page);
      if (this.over) return;
      if (spot.gone) {
        say(step, ": the page had changed");
        break;
      }
      const {error, ...done} = await this.act(step, spot, surface, page);
      if (this.over) return;
      say(step, error ? ": " + error : "");
      taken.push({index, ...done});
      // After another page has loaded, the rest was meant for a page that is gone.
      if (done.result !== "applied" || done.effect === "navigated") break;
    }
    const last = taken.at(-1);
    const all = taken.length === steps.length && last.result === "applied";
    const result = all ? "applied" : last && last.result !== "applied" && (last.result === "outcome_unknown" || taken.length === 1)
      ? last.result : taken.length ? "interrupted" : "failed";
    const effect = ["navigated", "changed", "scrolled"].find(kind => taken.some(each => each.effect === kind)) ?? "none";
    receipt(result, effect, {steps: taken});
  }

  /** What the host saw happen after acting: navigated, changed, scrolled or none. */
  async effect(surface, world, action) {
    let seen = {changes: 0, moved: false};
    for (const start = Date.now(); Date.now() - start < 4000 && !this.over;) {
      await sleep(150);
      try {
        // A page kept by the browser for the back button may never answer, so do not wait for long.
        seen = await Promise.race([
          surface.page.run(world, watched),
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
    if (model === this.helper) this.show("note", {text: message.judge ? "Checking the answer with the stronger model." : "Asking the stronger model."});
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

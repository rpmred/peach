// Everything that is Chrome's own lives here: one page, driven through chrome.debugger, which
// only this extension can use. A host for another engine supplies a class with these methods,
// and host.js, page.js and the agent stay as they are.

export class ChromePage {
  static label = "Chrome extension " + chrome.runtime.getManifest().version;

  /** Whether this browser can give the agent a page that starts signed out. */
  static canOpen() {
    return chrome.extension.isAllowedIncognitoAccess();
  }

  /** `gone()` is called when the person closes the page or presses Cancel on Chrome's bar. */
  constructor(gone) {
    this.response = {status: 0, challenge: false};
    this.onEvent = (source, method, params) => {
      if (source.tabId !== this.tabId || method !== "Network.responseReceived") return;
      if (params.type !== "Document" || params.frameId !== this.frame) return;
      this.response = {
        status: params.response.status,
        challenge: Object.entries(params.response.headers)
          .some(([name, value]) => name.toLowerCase() === "cf-mitigated" && value === "challenge")
      };
    };
    this.onDetach = source => {
      if (source.tabId !== this.tabId || this.closed) return;
      this.closed = true;
      gone();
    };
  }

  command(method, params = {}) {
    return chrome.debugger.sendCommand({tabId: this.tabId}, method, params);
  }

  /** Open the address in a private window, so the page starts signed out. Returns an error text, or nothing. */
  async open(url) {
    const made = await chrome.windows.create({incognito: true, focused: false, url: "about:blank"});
    this.tabId = made.tabs[0].id;
    chrome.debugger.onEvent.addListener(this.onEvent);
    chrome.debugger.onDetach.addListener(this.onDetach);
    await chrome.debugger.attach({tabId: this.tabId}, "1.3");
    this.frame = (await this.command("Page.getFrameTree")).frameTree.frame.id;
    await this.command("Network.enable");
    return (await this.command("Page.navigate", {url})).errorText;
  }

  /** A fresh world in the page that the page's own scripts cannot see into. */
  async world() {
    return (await this.command("Page.createIsolatedWorld", {frameId: this.frame})).executionContextId;
  }

  /** Run one function from page.js in a world, and return what it returns. */
  async run(world, fn, ...args) {
    const answer = await this.command("Runtime.evaluate", {
      expression: `(${fn})(${args.map(arg => JSON.stringify(arg)).join(",")})`,
      contextId: world, returnByValue: true
    });
    if (answer.exceptionDetails) throw Error(answer.exceptionDetails.exception?.description ?? "The page script failed");
    return answer.result.value;
  }

  /** A real press and release of the mouse at a point in the page. */
  async press(x, y) {
    const mouse = {x, y, button: "left", clickCount: 1};
    await this.command("Input.dispatchMouseEvent", {type: "mouseMoved", x, y});
    await this.command("Input.dispatchMouseEvent", {type: "mousePressed", ...mouse});
    await this.command("Input.dispatchMouseEvent", {type: "mouseReleased", ...mouse});
  }

  /** A real turn of the wheel. */
  wheel(x, y, down) {
    return this.command("Input.dispatchMouseEvent", {type: "mouseWheel", x, y, deltaX: 0, deltaY: down});
  }

  /** A real hover movement to a point in the page. */
  hover(x, y) {
    return this.command("Input.dispatchMouseEvent", {type: "mouseMoved", x, y});
  }

  /** A real key press (Enter, Escape, Tab, etc.) with optional modifiers. */
  async key(key, modifiers = []) {
    const bits = {alt: 1, ctrl: 2, meta: 4, shift: 8};
    const mask = modifiers.reduce((acc, m) => acc | (bits[m] ?? 0), 0);
    await this.command("Input.dispatchKeyEvent", {type: "keyDown", key, modifiers: mask});
    await this.command("Input.dispatchKeyEvent", {type: "keyUp", key, modifiers: mask});
  }

  /** The page before this one in the tab's history, or nothing if there is none. */
  async earlier() {
    const history = await this.command("Page.getNavigationHistory");
    return history.currentIndex < 1 ? undefined : history.entries[history.currentIndex - 1].id;
  }

  back(entry) {
    return this.command("Page.navigateToHistoryEntry", {entryId: entry});
  }

  /** Let go of the page. It stays open for the person. */
  close() {
    this.closed = true;
    chrome.debugger.onEvent.removeListener(this.onEvent);
    chrome.debugger.onDetach.removeListener(this.onDetach);
    if (this.tabId !== undefined) chrome.debugger.detach({tabId: this.tabId}).catch(() => {});
  }
}

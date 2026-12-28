// Everything that is Chrome's own lives here: one page, driven through chrome.debugger, which
// only this extension can use. A host for another engine supplies a class with these methods,
// and host.js, page.js and the agent stay as they are.

// Keys by the name a page sees: [code, number, the text the key types if any].
const KEYS = {
  Enter: ["Enter", 13, "\r"], NumpadEnter: ["NumpadEnter", 13, "\r"], Tab: ["Tab", 9], Escape: ["Escape", 27],
  Backspace: ["Backspace", 8], Delete: ["Delete", 46], " ": ["Space", 32, " "],
  ArrowLeft: ["ArrowLeft", 37], ArrowUp: ["ArrowUp", 38], ArrowRight: ["ArrowRight", 39], ArrowDown: ["ArrowDown", 40],
  PageUp: ["PageUp", 33], PageDown: ["PageDown", 34], End: ["End", 35], Home: ["Home", 36]
};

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

  /**
   * Open the address in a private window, so the page starts signed out. Returns an error text, or nothing.
   * With `beside`, the page opens as a tab behind that page, in its private window.
   */
  async open(url, beside) {
    if (beside) {
      this.windowId = beside.windowId;
      this.tabId = (await chrome.tabs.create({windowId: beside.windowId, url: "about:blank", active: false})).id;
    } else {
      const made = await chrome.windows.create({incognito: true, focused: false, url: "about:blank"});
      this.windowId = made.id;
      this.tabId = made.tabs[0].id;
    }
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

  /** A real press and release of one key, with the keys held beside it. A key this does not know is refused. */
  async key(key, modifiers = []) {
    const bits = {alt: 1, ctrl: 2, meta: 4, shift: 8};
    const mask = modifiers.reduce((acc, m) => acc | (bits[m] ?? 0), 0);
    const named = KEYS[key === "Space" ? " " : key];
    let event;
    if (named) {
      const [code, number, text] = named;
      event = {key: key === "Space" ? " " : key, code, windowsVirtualKeyCode: number, nativeVirtualKeyCode: number,
        ...(text && !(mask & 7) ? {text, unmodifiedText: text} : {})};
    } else if ([...key].length === 1) {
      const number = /[a-z0-9]/i.test(key) ? key.toUpperCase().charCodeAt(0) : 0;
      event = {key, windowsVirtualKeyCode: number, nativeVirtualKeyCode: number, ...(mask & 7 ? {} : {text: key, unmodifiedText: key})};
    } else {
      throw Error(`Peach does not know the key "${key}"`);
    }
    await this.command("Input.dispatchKeyEvent", {type: event.text ? "keyDown" : "rawKeyDown", modifiers: mask, ...event});
    await this.command("Input.dispatchKeyEvent", {type: "keyUp", modifiers: mask, ...event});
  }

  /** Real keys for a text, one character at a time, into whatever holds the keyboard. */
  async text(words) {
    for (const each of words) {
      if (each === "\n") await this.key("Enter");
      else {
        await this.command("Input.dispatchKeyEvent", {type: "keyDown", key: each, text: each, unmodifiedText: each});
        await this.command("Input.dispatchKeyEvent", {type: "keyUp", key: each});
      }
    }
  }

  /** Empty the field that holds the keyboard: select all of it, then one real Backspace. */
  async empty() {
    await this.command("Input.dispatchKeyEvent", {type: "rawKeyDown", key: "a", commands: ["selectAll"]});
    await this.command("Input.dispatchKeyEvent", {type: "keyUp", key: "a"});
    await this.key("Backspace");
  }

  /** The page before this one in the tab's history, or nothing if there is none. */
  async earlier() {
    const history = await this.command("Page.getNavigationHistory");
    // The window's own first, empty page is not a page of the job to go back to.
    const before = history.entries[history.currentIndex - 1];
    return before && /^https?:/.test(before.url) ? before.id : undefined;
  }

  back(entry) {
    return this.command("Page.navigateToHistoryEntry", {entryId: entry});
  }

  /** Let go of a page that was only read, and close it. */
  async shut() {
    this.close();
    if (this.tabId !== undefined) await chrome.tabs.remove(this.tabId).catch(() => {});
  }

  /** Let go of the page. It stays open for the person. */
  close() {
    this.closed = true;
    chrome.debugger.onEvent.removeListener(this.onEvent);
    chrome.debugger.onDetach.removeListener(this.onDetach);
    if (this.tabId !== undefined) chrome.debugger.detach({tabId: this.tabId}).catch(() => {});
  }
}

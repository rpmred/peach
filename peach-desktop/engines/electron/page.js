// One page in Electron, with the same few methods that chrome.js gives the host. Everything is
// called from inside the program: no debugging port is open and no debugger is attached.
const {BrowserWindow, Menu} = require("electron");

const WORLD = 999;

class ElectronPage {
  /** `reader` is the text of page.js, the same file every engine uses. */
  constructor(reader) {
    this.reader = reader.replaceAll("export function", "function");
    this.status = 0;
    // No menu bar of the program's own: on Linux and Windows it arrives after the page has
    // loaded and takes 27 pixels of height from it, which the page can see. First run, 52328662953.
    Menu.setApplicationMenu(null);
    this.window = new BrowserWindow({
      width: 1280, height: 800, useContentSize: true,
      webPreferences: {contextIsolation: true, nodeIntegration: false, sandbox: true}
    });
    this.contents = this.window.webContents;
    this.contents.on("did-navigate", (event, url, code) => { this.status = code; });
  }

  /** Load an address. Returns what went wrong, or nothing when the page has loaded. */
  async open(url) {
    // The window is laid out and has the keyboard before any page is in it. Electron only
    // passes input on to a window that has it.
    await this.window.loadURL("about:blank");
    this.window.show();
    this.window.focus();
    this.contents.focus();
    await new Promise(done => setTimeout(done, 1000));
    try {
      await this.window.loadURL(url);
    } catch (error) {
      return String(error.message);
    }
    // Chromium drops a press, and says nothing, while it holds back the first picture of a new
    // page (widget_input_handler_manager.h, kDeferCommits, read and not traced). A page can be
    // loaded before that picture is out, so wait for it. Without the wait the press was lost in
    // 3 of 6 runs on Linux, with it in none of 8 (run 52339109752).
    for (let i = 0; i < 100 && !await this.painted(); i++) await new Promise(done => setTimeout(done, 50));
    if (!await this.painted()) return "The page loaded but did not paint in time";
  }

  /** Whether anything of the page has been on the screen yet. */
  painted() {
    return this.contents.executeJavaScriptInIsolatedWorld(
      WORLD, [{code: "performance.getEntriesByType('paint').length > 0"}]);
  }

  /** Run one call of page.js, such as collect("o-1"), in a world the page's scripts cannot reach. */
  run(call) {
    return this.contents.executeJavaScriptInIsolatedWorld(WORLD, [{code: `${this.reader}\n${call}`}]);
  }

  /** Evaluate in the page's own world, as the page's scripts would. Only tests need this. */
  asThePage(expression) {
    return this.contents.executeJavaScript(expression);
  }

  /** A real press and release of the mouse at a point in the page. */
  press(x, y) {
    x = Math.round(x);
    y = Math.round(y);
    this.contents.sendInputEvent({type: "mouseMove", x, y});
    this.contents.sendInputEvent({type: "mouseDown", x, y, button: "left", clickCount: 1});
    this.contents.sendInputEvent({type: "mouseUp", x, y, button: "left", clickCount: 1});
  }

  close() {
    this.window.destroy();
  }
}

module.exports = {ElectronPage};

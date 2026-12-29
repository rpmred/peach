"use strict";

const ui = Object.fromEntries([...document.querySelectorAll("[id]")].map(e => [e.id, e]));
const pending = [];
let reviewing, clearing = false;
let port, active, snapshot, paused = false, stopping = false, epoch = 0;

function append(parent, tag, text, cls = "") {
  const node = document.createElement(tag);
  node.textContent = text;
  node.className = cls;
  parent.append(node);
  return node;
}

function resetTab() {
  ++epoch;
  reviewing = snapshot = null;
  ui.snapshot.replaceChildren();
  ui.notice.textContent = "";
  ui.inspect.disabled = clearing || !port;
}

async function jump(page, ref) {
  const result = await scrollToHeading(() => snapshot, page.id, ref);
  if (result !== "applied" && snapshot?.observation === page) {
    resetTab();
    ui.notice.textContent = "Page changed or unavailable. Review this tab again.";
  }
}

ui.inspect.onclick = async () => {
  if (clearing || !port) return;
  resetTab();
  const id = epoch;
  ui.inspect.disabled = true;
  ui.notice.textContent = "Reading this tab…";
  try {
    const tab = await currentTab();
    if (id !== epoch) return;
    reviewing = {tabId: tab.id, windowId: tab.windowId};
    const page = await observeTab(tab, crypto.randomUUID());
    if (id !== epoch || !port) return;
    snapshot = page;
    port.postMessage({action: "inspect", scripts: snapshot.scripts, remember: ui.remember.checked, id});
  } catch {
    if (id !== epoch) return;
    ui.notice.textContent = "Click the Peach toolbar icon on an ordinary web page, then try again.";
    ui.inspect.disabled = clearing || !port;
  }
};

function renderSnapshot(message) {
  if (!snapshot || message.id !== epoch) return;
  const page = snapshot;
  ui.inspect.disabled = false;
  ui.notice.textContent = page.site;
  for (const {text, ref} of page.observation.headings) {
    append(ui.snapshot, "button", text, "jump").onclick = () => jump(page.observation, ref);
  }
  const rows = message.scripts;
  const concerns = rows.filter(r => r.classification !== "unknown").length;
  const details = append(ui.snapshot, "details", "");
  append(details, "summary", rows.length + " of " + page.total + " scripts · " + concerns + " flagged");
  details.open = concerns > 0;
  append(details, "small", "External scripts are references only. Unknown does not mean safe.");
  const list = append(details, "ul", "");
  rows.forEach((row, i) => {
    const name = page.scripts[i].url ? new URL(page.scripts[i].url).hostname :
      row.sha256 ? "Inline " + row.sha256.slice(0, 10) : "Unhashed";
    const seen = row.sightings ? " · seen " + row.sightings + "×" : "";
    const product = row.products.length ? " · possible " + row.products.join(", ") : "";
    const reason = row.classification === "unknown" ? "" : " · " + row.reason;
    append(list, "li", name + product + seen + " · " + row.classification + reason,
      reason ? "warning" : "");
  });
}

function updateQueue() {
  ui.add.disabled = !port || stopping || pending.length + Number(!!active) >= 5;
  ui.stop.disabled = stopping || (!active && !pending.length);
  ui.pause.disabled = ui.stop.disabled;
  ui.pause.textContent = paused ? "Resume queue" : "Pause queue";
  ui.progress.textContent = stopping ? "Stopping…" : (active ? "Reading " + active.hostname + ". " : "") +
    (pending.length ? pending.length + " waiting. " : "") +
    (paused ? "Paused after the current page." : "");
}

function next() {
  if (port && !active && !paused && !stopping && pending.length) {
    active = pending.shift();
    port.postMessage({action: "read", authorized: true, url: active.href});
  }
  if (!active && !pending.length) paused = false;
  updateQueue();
}

ui.url.oninput = () => ui.url.setCustomValidity("");
ui.request.onsubmit = event => {
  event.preventDefault();
  if (ui.add.disabled) return;
  try {
    const url = new URL(ui.url.value);
    if (url.protocol !== "https:" || url.port || url.username || url.password || /[?#]/.test(url.href))
      throw Error("Unsupported address");
    pending.push(url);
    ui.url.value = "";
    next();
  } catch {
    ui.url.setCustomValidity("Use HTTPS without a port, credentials, query or fragment.");
    ui.url.reportValidity();
  }
};
ui.pause.onclick = () => { paused = !paused; next(); };
ui.stop.onclick = () => {
  pending.length = 0;
  stopping = true;
  port.postMessage({action: "stop"});
  updateQueue();
};
ui.forget.onclick = () => {
  // Invalidate outstanding hashing before queuing the delete on this port.
  clearing = true;
  ui.forget.disabled = true;
  resetTab();
  port.postMessage({action: "forget"});
};

function receive(message) {
  if (message.status === "inspected") return renderSnapshot(message);
  if (message.status === "cleared") {
    clearing = ui.forget.disabled = false;
    resetTab();
    ui.notice.textContent = "History cleared.";
    return;
  }
  if (message.status === "stopped") {
    active = null;
    paused = stopping = false;
    updateQueue();
    ui.progress.textContent = "Stopped.";
    return;
  }
  if (!active || stopping) return;
  const url = active;
  const card = document.createElement("article");
  ui.results.prepend(card);
  if (ui.results.children.length > 5) ui.results.lastElementChild.remove();
  append(card, "small", url.href);
  if (message.status === "ready") {
    const page = previewObservation(message);
    append(card, "h3", page.title || url.hostname);
    append(card, "p", page.excerpt || "No paragraph preview available.");
    const list = append(card, "ul", "");
    for (const {text} of page.headings) append(list, "li", text);
    append(card, "button", "Open in my browser").onclick = () => chrome.tabs.create({url: url.href});
  } else {
    append(card, "p", message.status === "blocked" ?
      "Access declined (" + message.code + "). No retry." : "Page unavailable. Check the public address.");
  }
  active = null;
  if (message.status === "blocked") pending.length = 0;
  next();
}

function connect() {
  port = chrome.runtime.connectNative("org.peach.companion");
  port.onMessage.addListener(receive);
  port.onDisconnect.addListener(() => {
    void chrome.runtime.lastError;
    port = active = null;
    clearing = false;
    paused = stopping = false;
    pending.length = 0;
    resetTab();
    updateQueue();
    ui.connection.textContent = "Disconnected";
    ui.setup.textContent = "Connect in Terminal with peach companion " + chrome.runtime.id;
    ui.retry.hidden = false;
    ui.forget.disabled = true;
  });
  ui.setup.textContent = "";
  ui.retry.hidden = true;
  ui.connection.textContent = "Local";
  ui.inspect.disabled = ui.forget.disabled = false;
  updateQueue();
}

function activated({windowId, tabId}) {
  if (reviewing?.windowId === windowId && reviewing.tabId !== tabId) resetTab();
}

chrome.tabs.onActivated.addListener(activated);
chrome.tabs.onUpdated.addListener((tabId, change) => {
  if (reviewing?.tabId === tabId && (change.status === "loading" || "url" in change)) resetTab();
});
chrome.tabs.onRemoved.addListener(tabId => {
  if (reviewing?.tabId === tabId) resetTab();
});
ui.retry.onclick = connect;
connect();

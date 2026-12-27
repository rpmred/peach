"use strict";

const ui = Object.fromEntries([...document.querySelectorAll("[id]")].map(e => [e.id, e]));
const pending = [];
let port, active, snapshot, paused = false, stopping = false, epoch = 0;

function append(parent, tag, text, cls = "") {
  const node = document.createElement(tag);
  node.textContent = text;
  node.className = cls;
  parent.append(node);
  return node;
}

// Runs once in Chrome's isolated world. No input values or source cross the boundary.
async function outline() {
  const headings = [...document.querySelectorAll("h1,h2,h3")].slice(0, 24)
    .map(h => h.innerText.trim().slice(0, 120));
  const scripts = [];
  let budget = 1048576;
  for (const script of [...document.scripts].slice(0, 128)) {
    if (script.hasAttribute("src")) {
      let url = "";
      try {
        const ref = new URL(script.src);
        if (["http:", "https:"].includes(ref.protocol) && (ref.origin + ref.pathname).length <= 1024)
          url = ref.origin + ref.pathname;
      } catch {}
      scripts.push({url});
      continue;
    }
    const source = script.textContent;
    if (!source || !crypto.subtle || source.length > budget ||
        (script.type && !/^(?:module|(?:text|application)\/javascript)$/i.test(script.type))) {
      scripts.push({});
      continue;
    }
    const bytes = new TextEncoder().encode(source);
    if (bytes.length > budget) {
      scripts.push({});
      continue;
    }
    budget -= bytes.length;
    const hash = new Uint8Array(await crypto.subtle.digest("SHA-256", bytes));
    const indicators = [];
    if (/\b(?:localStorage|sessionStorage|document\s*\.\s*cookie)\b/i.test(source))
      indicators.push("storage-reference");
    if (/\b(?:keydown|keyup|keypress)\b/i.test(source)) indicators.push("key-event");
    if (/\b(?:fetch|sendBeacon|XMLHttpRequest)\b/i.test(source)) indicators.push("outbound-api");
    if (/ignore\s+(?:all\s+)?(?:previous|prior)\s+instructions/i.test(source))
      indicators.push("instruction-text");
    scripts.push({sha256: Array.from(hash, b => b.toString(16).padStart(2, "0")).join(""), indicators});
  }
  return {headings, scripts, total: document.scripts.length, site: location.hostname};
}

function resetTab() {
  ++epoch;
  snapshot = null;
  ui.snapshot.replaceChildren();
  ui.notice.textContent = "";
  ui.inspect.disabled = !port;
}

async function currentTab() {
  const [tab] = await chrome.tabs.query({active: true, currentWindow: true});
  if (!tab || tab.incognito || !/^https?:\/\//.test(tab.url)) throw Error("Unavailable");
  return tab;
}

async function jump(page, index) {
  try {
    if (snapshot !== page || (await currentTab()).id !== page.tabId) return;
    await chrome.scripting.executeScript({
      target: {tabId: page.tabId, documentIds: [page.documentId]},
      func: (i, label) => {
        const h = document.querySelectorAll("h1,h2,h3")[i];
        if (h?.innerText.trim().slice(0, 120) === label) h.scrollIntoView({block: "center"});
      }, args: [index, page.headings[index]]
    });
  } catch { resetTab(); }
}

ui.inspect.onclick = async () => {
  resetTab();
  const id = epoch;
  ui.inspect.disabled = true;
  ui.notice.textContent = "Reading this tab…";
  try {
    const {id: tabId} = await currentTab();
    const [frame] = await chrome.scripting.executeScript({target: {tabId}, func: outline});
    if (id !== epoch || !port) return;
    snapshot = {...frame.result, tabId, documentId: frame.documentId};
    port.postMessage({action: "inspect", scripts: snapshot.scripts, remember: ui.remember.checked, id});
  } catch {
    if (id !== epoch) return;
    ui.notice.textContent = "Click the Peach toolbar icon on an ordinary web page, then try again.";
    ui.inspect.disabled = !port;
  }
};

function renderSnapshot(message) {
  if (!snapshot || message.id !== epoch) return;
  const page = snapshot;
  ui.inspect.disabled = false;
  ui.notice.textContent = page.site;
  page.headings.forEach((text, i) => {
    if (text) append(ui.snapshot, "button", text, "jump").onclick = () => jump(page, i);
  });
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
ui.forget.onclick = () => port.postMessage({action: "forget"});

function receive(message) {
  if (message.status === "inspected") return renderSnapshot(message);
  if (message.status === "cleared") {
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
    append(card, "h3", message.title || url.hostname);
    append(card, "p", message.preview || "No paragraph preview available.");
    const list = append(card, "ul", "");
    for (const text of message.headings) append(list, "li", text);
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

chrome.tabs.onActivated.addListener(resetTab);
chrome.tabs.onUpdated.addListener((tabId, change) => {
  if (change.status === "loading" && (!snapshot || snapshot.tabId === tabId)) resetTab();
});
ui.retry.onclick = connect;
connect();

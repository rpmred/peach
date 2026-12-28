"use strict";

// Runs once in Chrome's isolated world. No input values or source cross the boundary.
async function outline(id) {
  const nodes = [...document.querySelectorAll("h1,h2,h3")].slice(0, 24);
  const headings = nodes.map(h => h.innerText.trim().slice(0, 120));
  // A reference must never resolve to a replacement node, even with identical text.
  // Only the isolated world knows the full URL and the live element identities.
  globalThis.peachOutline = {id, href: location.href, nodes: nodes.map(h => new WeakRef(h))};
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

// Executed in the same isolated world, with Chrome enforcing documentId.
function scrollInDocument(id, index, label) {
  const saved = globalThis.peachOutline;
  if (saved?.id !== id || location.href !== saved.href) return false;
  const node = saved.nodes[index]?.deref();
  if (!node || document.querySelectorAll("h1,h2,h3")[index] !== node ||
      node.innerText.trim().slice(0, 120) !== label) return false;
  node.scrollIntoView({block: "center"});
  return true;
}

async function currentTab() {
  const [tab] = await chrome.tabs.query({active: true, currentWindow: true});
  if (!tab || tab.incognito || !/^https?:\/\//.test(tab.url)) throw Error("Unavailable");
  return tab;
}

async function observeTab(tab, id) {
  const [frame] = await chrome.scripting.executeScript({
    target: {tabId: tab.id}, func: outline, args: [id]
  });
  const current = await currentTab();
  if (!frame?.documentId || current.id !== tab.id || current.url !== tab.url)
    throw Error("Page changed");
  const {headings, ...metadata} = frame.result;
  return {
    observation: liveObservation(id, headings),
    target: {tabId: tab.id, documentIds: [frame.documentId]},
    ...metadata
  };
}

// The caller supplies only (observation id, ref). Resolve the target here and
// check again after asynchronous tab lookup, immediately before dispatch.
async function scrollToHeading(current, id, ref) {
  const page = current();
  const decision = checkHeading(page?.observation, id, ref);
  if (decision !== "ready") return decision;
  const heading = page.observation.headings.find(h => h.ref === ref);
  try {
    const tab = await currentTab();
    if (current() !== page || tab.id !== page.target.tabId) return "stale";
    const [frame] = await chrome.scripting.executeScript({
      target: page.target, func: scrollInDocument, args: [id, Number(ref), heading.text]
    });
    return frame?.result === true ? "applied" : "stale";
  } catch {
    return "unavailable";
  }
}

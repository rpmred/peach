// Isolated-world v2.1 DOM extractor and interaction helpers for Peach Android WebView.
function collect(id) {
  const visible = el => el && typeof el.checkVisibility === "function" && el.checkVisibility({visibilityProperty: true, opacityProperty: true});
  const clean = (text, most) => String(text ?? "").replace(/\s+/g, " ").trim().slice(0, most);
  const ROLES = ["button", "link", "tab", "menuitem", "checkbox", "radio", "switch", "combobox", "searchbox", "textbox"];
  const CONTROLS = "a[href],button,input:not([type=hidden]),select,textarea,summary," +
    ROLES.map(r => `[role=${r}]`).join(",") + ',[contenteditable=""],[contenteditable=true]';
  const field = el => el instanceof HTMLInputElement || el instanceof HTMLSelectElement || el instanceof HTMLTextAreaElement;
  const presses = el => el instanceof HTMLInputElement && ["submit", "button", "reset", "image"].includes(el.type);
  const tickable = el => el instanceof HTMLInputElement && (el.type === "checkbox" || el.type === "radio");

  function role(el) {
    const given = el.getAttribute("role");
    if (ROLES.includes(given)) return given;
    if (el instanceof HTMLAnchorElement) return "link";
    if (el instanceof HTMLSelectElement) return "combobox";
    if (el instanceof HTMLInputElement) {
      if (presses(el)) return "button";
      if (el.type === "checkbox" || el.type === "radio") return el.type;
      return el.type === "search" ? "searchbox" : "textbox";
    }
    return el instanceof HTMLButtonElement || el.localName === "summary" ? "button" : "textbox";
  }

  function name(el) {
    const ids = el.getAttribute("aria-labelledby");
    let found = el.getAttribute("aria-label") ||
      (ids && ids.split(/\s+/).map(i => document.getElementById(i)?.innerText ?? "").join(" ")) ||
      (el.labels?.length ? [...el.labels].map(label => {
        if (!label.querySelector("select")) return label.innerText;
        const copy = label.cloneNode(true);
        for (const list of copy.querySelectorAll("select")) list.remove();
        return copy.textContent;
      }).join(" ") : "");
    if (!clean(found) && presses(el)) found = el.type === "image" ? el.alt : el.value || el.type;
    if (!clean(found) && !field(el)) found = el.innerText || el.querySelector("img[alt]")?.alt;
    if (!clean(found)) found = el.getAttribute("placeholder") || el.getAttribute("title") || el.getAttribute("name");
    return clean(found, 200);
  }

  function searches(form) {
    if (form.closest("[role=search]") || form.querySelector("input[type=search]")) return true;
    const typed = [...form.elements].filter(el => el instanceof HTMLTextAreaElement ||
      el instanceof HTMLSelectElement || (el instanceof HTMLInputElement &&
        !["hidden", "submit", "button", "reset", "image"].includes(el.type)));
    return form.method === "get" && typed.length === 1 && typed[0].type === "text";
  }

  function submits(el) {
    if (el instanceof HTMLAnchorElement) return /^https?:$/.test(el.protocol) ? "no" : "unsure";
    const sends = (el instanceof HTMLButtonElement && el.type === "submit") ||
      (el instanceof HTMLInputElement && (el.type === "submit" || el.type === "image"));
    if (sends) return el.form ? "yes" : "unsure";
    if (el instanceof HTMLSelectElement || el instanceof HTMLTextAreaElement) return "no";
    if (el instanceof HTMLInputElement && !["checkbox", "radio", "button", "reset"].includes(el.type)) return "no";
    return "unsure";
  }

  function secret(el) {
    if (!(el instanceof HTMLInputElement)) return false;
    if (el.type === "password") return true;
    if (/(^|\s)(current-password|new-password|one-time-code|cc-(number|csc|exp|exp-month|exp-year))(\s|$)/i.test(el.autocomplete)) return true;
    return !["checkbox", "radio", "button", "submit", "reset", "image"].includes(el.type) &&
      /card.?(number|no\b)|credit.?card|security.?code|\bcv[cv]2?\b|one.?time.?(code|password)|\botp\b|verification.?code/i
        .test([name(el), el.name, el.id].join(" "));
  }

  function checked(el, kind) {
    if (el instanceof HTMLInputElement && (el.type === "checkbox" || el.type === "radio")) return el.checked;
    const said = el.getAttribute(kind === "tab" ? "aria-selected" : "aria-checked");
    if (["checkbox", "radio", "switch", "tab"].includes(kind) && said !== null) return said === "true";
  }

  function group(el) {
    const legend = el.closest("fieldset")?.querySelector("legend");
    if (legend && !legend.contains(el)) return clean(legend.innerText, 200);
    for (let around = el.parentElement; around && around !== document.body; around = around.parentElement) {
      const ids = around.getAttribute("aria-labelledby");
      const named = around.getAttribute("aria-label") ||
        (ids && ids.split(/\s+/).map(i => document.getElementById(i)?.innerText ?? "").join(" "));
      if (clean(named)) return clean(named, 200);
      const title = around.querySelector("h1,h2,h3,h4,h5,h6,[role=heading],caption");
      if (title && !title.contains(el) && clean(title.innerText)) return clean(title.innerText, 200);
    }
  }

  function overlayOf(el) {
    for (let c = el; c && c !== document.body && c !== document.documentElement; c = c.parentElement || c.getRootNode?.()?.host) {
      if (c.localName === "dialog" || c.getAttribute?.("role") === "dialog" || c.getAttribute?.("aria-modal") === "true") return c;
      if (c instanceof Element && ["fixed", "sticky"].includes(getComputedStyle(c).position)) return c;
    }
    return null;
  }

  function occludedByOverlay(el) {
    const box = [...el.getClientRects()].find(r => r.width >= 1 && r.height >= 1);
    if (!box) return false;
    const x = box.left + box.width / 2, y = box.top + box.height / 2;
    if (x < 0 || y < 0 || x >= innerWidth || y >= innerHeight) return false;
    const hit = document.elementFromPoint(x, y);
    if (!hit || hit === el) return false;
    const ov = overlayOf(hit);
    if (ov && !ov.contains(el) && ov !== el) return true;
    return false;
  }

  function place(el) {
    for (const shown of [el, ...(tickable(el) ? el.labels : [])]) {
      if (!visible(shown)) continue;
      const box = [...shown.getClientRects()].find(p => p.width >= 1 && p.height >= 1);
      if (!box) continue;
      const x = box.left + box.width / 2, y = box.top + box.height / 2;
      if (x >= 0 && y >= 0 && x < innerWidth && y < innerHeight) {
        const hit = document.elementFromPoint(x, y);
        const root = shown.getRootNode?.();
        const inShadow = root instanceof ShadowRoot && (hit === root.host || root.host.contains(hit));
        if (hit && !inShadow && shown !== hit && !shown.contains(hit) && el !== hit &&
            ![...(el.labels ?? [])].some(label => label.contains(hit))) continue;
      }
      return {shown, box};
    }
  }

  const nodes = new Map(), names = new Map(), pressed = new Map();
  const elements = [], text = [], boxes = {}, search = [];
  const complete = {text: true, elements: true, frames: true};
  const onScreen = box => box.bottom > 0 && box.top < innerHeight && box.right > 0 && box.left < innerWidth;
  const first = (list, box) => [...list.filter(e => onScreen(box(e))), ...list.filter(e => !onScreen(box(e)))];

  const controls = [];
  function walkControls(root) {
    if (!root) return;
    for (const el of root.querySelectorAll(CONTROLS)) {
      if (el.closest?.("[aria-hidden=true],[inert]")) continue;
      const where = place(el);
      if (where) controls.push({el, where});
    }
    for (const el of root.querySelectorAll("*")) {
      if (el.shadowRoot && visible(el)) walkControls(el.shadowRoot);
    }
  }
  walkControls(document);

  for (const {el, where} of first(controls, e => e.where.box)) {
    if (elements.length === 200) { complete.elements = false; break; }
    const ref = "e" + elements.length, box = where.box;
    const item = {ref, role: role(el), name: name(el), submits: submits(el),
      enabled: !el.disabled && el.getAttribute("aria-disabled") !== "true"};
    if (el instanceof HTMLTextAreaElement || (el instanceof HTMLInputElement && item.submits === "no"))
      item.filled = el.value !== "";
    if (secret(el)) item.secret = true;
    if (el instanceof HTMLSelectElement) {
      const opts = [...el.options].map(o => clean(o.textContent || o.label || o.value, 200)).filter(Boolean).slice(0, 50);
      if (opts.length) item.options = opts;
      const chosen = el.selectedOptions?.[0] ?? [...el.options].find(o => o.defaultSelected && !o.disabled);
      const chosenText = chosen ? clean(chosen.textContent || chosen.label || chosen.value, 200) : "";
      if (chosenText) item.selected = chosenText;
    }
    const ticked = checked(el, item.role);
    if (ticked !== undefined) item.checked = ticked;
    if (el.form && searches(el.form) && (item.submits === "yes" || el instanceof HTMLInputElement)) search.push(ref);
    else if (!item.secret && (el instanceof HTMLTextAreaElement || (el instanceof HTMLInputElement && item.submits === "no" && !el.form))) search.push(ref);
    elements.push(item); nodes.set(ref, el); pressed.set(ref, where.shown); names.set(ref, item.name);
    const l = Math.max(0, box.left), t = Math.max(0, box.top), r = Math.min(innerWidth, box.right), b = Math.min(innerHeight, box.bottom);
    if (r > l && b > t) boxes[ref] = [l, t, r - l, b - t];
  }

  const alike = new Map();
  for (const item of elements) {
    const key = item.role + "\n" + item.name;
    alike.set(key, [...(alike.get(key) ?? []), item]);
  }
  for (const same of alike.values()) {
    if (same.length < 2) continue;
    for (const item of same) { const belongs = group(nodes.get(item.ref)); if (belongs) item.group = belongs; }
  }

  const inline = new Map();
  const flows = el => { if (!inline.has(el)) inline.set(el, /^(inline|contents)/.test(getComputedStyle(el).display)); return inline.get(el); };
  const SKIP = "script,style,noscript,template,button,select,textarea,svg,[aria-hidden=true],[inert]";
  const blocks = new Map();
  function walkText(node) {
    if (node.nodeType === 3) {
      const parent = node.parentElement;
      if (!/\S/.test(node.data) || !parent || parent.closest(SKIP) || !visible(parent) || occludedByOverlay(parent)) return;
      let block = parent;
      while (block !== document.body && block.parentElement && flows(block)) block = block.parentElement;
      blocks.set(block, (blocks.get(block) ?? "") + " " + node.data);
      return;
    }
    if (node.nodeType !== 1 || node.matches?.(SKIP) || !visible(node)) return;
    if (node.shadowRoot) for (const c of node.shadowRoot.childNodes) walkText(c);
    for (const c of node.childNodes) walkText(c);
  }
  if (document.body) walkText(document.body);

  for (const [block, words] of first([...blocks], e => e[0].getBoundingClientRect())) {
    const heading = /^H([1-6])$/.exec(block.tagName);
    const kind = heading ? "heading" : {P: "paragraph", LI: "listitem", TD: "cell", TH: "cell"}[block.tagName] ?? "text";
    for (let rest = clean(words); rest;) {
      if (text.length === 400) { complete.text = false; break; }
      let cut = rest.length <= 500 ? rest.length : rest.lastIndexOf(" ", 500);
      if (cut <= 0) cut = 500;
      const ref = "t" + text.length;
      text.push(heading ? {ref, role: kind, level: Number(heading[1]), text: rest.slice(0, cut)} : {ref, role: kind, text: rest.slice(0, cut)});
      nodes.set(ref, block);
      rest = rest.slice(cut).trim();
    }
  }

  let captcha = false;
  const frames = [];
  for (const frame of document.querySelectorAll("iframe")) {
    const box = frame.getBoundingClientRect();
    if (!visible(frame) || box.width < 30 || box.height < 30) continue;
    complete.frames = false;
    let from; try { from = new URL(frame.src); } catch { continue; }
    if (frames.length < 50) frames.push({id: "f-" + (frames.length + 1), origin: from.origin, readable: false});
    const google = /(^|\.)(google\.com|recaptcha\.net)$/.test(from.hostname) &&
      /\/recaptcha\/(api2|enterprise)\/(anchor|bframe)/.test(from.pathname) && from.searchParams.get("size") !== "invisible";
    if (google || /(^|\.)hcaptcha\.com$/.test(from.hostname) || from.hostname === "challenges.cloudflare.com") captcha = true;
  }

  const tools = [];
  try {
    const raw = document.getElementById("peach-site-tools")?.textContent;
    const parsed = raw ? JSON.parse(raw) : null;
    if (Array.isArray(parsed)) {
      for (const t of parsed.slice(0, 50)) {
        if (t && typeof t.name === "string" && typeof t.description === "string") {
          tools.push({
            name: clean(t.name, 128), description: clean(t.description, 500),
            submits: ["yes", "no", "unsure"].includes(t.submits) ? t.submits : "unsure",
            parameters: t.parameters && typeof t.parameters === "object" ? t.parameters : undefined,
            source: "site"
          });
        }
      }
    }
  } catch {}

  const VALID_BARRIERS = ["none", "denied", "missing", "challenge", "captcha", "login", "interstitial", "unsupported", "unknown"];
  const bAttr = document.body?.getAttribute("data-peach-barrier") || document.querySelector("[data-peach-barrier]")?.getAttribute("data-peach-barrier");
  const barrierAttr = VALID_BARRIERS.includes(bAttr) ? bAttr : null;

  globalThis.peachPage = {id, nodes, names, pressed, name};
  return {
    url: location.href, title: document.title.slice(0, 500), ready: document.readyState,
    status: performance.getEntriesByType("navigation")[0]?.responseStatus ?? 0,
    width: innerWidth, height: innerHeight, captcha, barrierAttr, text, elements, boxes, frames, tools, complete, search
  };
}

function locate(id, ref) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el) return {gone: "unavailable"};
  const shown = page.pressed.get(ref) ?? el;
  if (!el.isConnected || !shown.isConnected || !shown.checkVisibility({visibilityProperty: true, opacityProperty: true}) ||
      (page.names.has(ref) && page.name(el) !== page.names.get(ref))) return {gone: "stale"};
  shown.scrollIntoView({block: "center", inline: "center", behavior: "instant"});
  const box = [...shown.getClientRects()].find(p => p.width >= 1 && p.height >= 1);
  if (!box) return {gone: "stale"};
  const x = Math.min(innerWidth - 1, Math.max(0, box.left + box.width / 2));
  const y = Math.min(innerHeight - 1, Math.max(0, box.top + box.height / 2));
  const hit = document.elementFromPoint(x, y);
  const reaches = hit && (shown === hit || shown.contains(hit) || el === hit || [...(el.labels ?? [])].some(l => l.contains(hit)));
  return reaches ? {x, y} : {gone: "covered"};
}

function leads(id, ref) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el || !el.isConnected) return {gone: el ? "stale" : "unavailable"};
  return el instanceof HTMLAnchorElement && /^https?:$/.test(el.protocol) ? {url: el.href} : {gone: "unavailable"};
}

function focus(id, ref) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el || !el.isConnected) return {gone: el ? "stale" : "unavailable"};
  el.focus({preventScroll: false});
  return document.activeElement === el ? {} : {gone: "unavailable"};
}

function holds(id, ref) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el || !el.isConnected) return {gone: el ? "stale" : "unavailable"};
  return {value: String(el.value ?? el.textContent ?? "")};
}

function choose(id, ref, option) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el || !el.isConnected || !(el instanceof HTMLSelectElement) || el.disabled) return {gone: el && !el.isConnected ? "stale" : "unavailable"};
  const plain = t => String(t ?? "").replace(/\s+/g, " ").trim().toLowerCase();
  const wanted = plain(option);
  const pick = [...el.options].find(o => !o.disabled && [o.textContent, o.label, o.value].some(t => plain(t) === wanted));
  if (!pick) return {gone: "unavailable"};
  if (!pick.selected) {
    pick.selected = true;
    el.dispatchEvent(new Event("input", {bubbles: true}));
    el.dispatchEvent(new Event("change", {bubbles: true}));
  }
  return {chosen: plain(el.selectedOptions[0]?.textContent) === plain(pick.textContent)};
}

function watch() {
  const seen = globalThis.peachWatch = {changes: 0, last: performance.now(), x: scrollX, y: scrollY, href: location.href};
  new MutationObserver(list => { seen.changes += list.length; seen.last = performance.now(); })
    .observe(document, {subtree: true, childList: true, attributes: true, characterData: true});
  return true;
}

function watched() {
  const seen = globalThis.peachWatch;
  if (!seen) return null;
  return {changes: seen.changes, quiet: performance.now() - seen.last, ready: document.readyState,
    moved: scrollX !== seen.x || scrollY !== seen.y, elsewhere: location.href !== seen.href};
}

globalThis.peachScript = {collect, locate, leads, focus, holds, choose, watch, watched};

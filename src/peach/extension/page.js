// These functions run inside the page, in a world of their own that the page's scripts
// cannot reach. The host sends each one as text, so none may use anything outside itself.

/** What a person could read and use on this page. Field contents never leave the page. */
export function collect(id) {
  const visible = el => el.checkVisibility({visibilityProperty: true, opacityProperty: true});
  const clean = (text, most) => String(text ?? "").replace(/\s+/g, " ").trim().slice(0, most);
  const ROLES = ["button", "link", "tab", "menuitem", "checkbox", "radio", "switch", "combobox",
    "searchbox", "textbox"];
  const CONTROLS = "a[href],button,input:not([type=hidden]),select,textarea,summary," +
    ROLES.map(role => `[role=${role}]`).join(",") + ',[contenteditable=""],[contenteditable=true]';
  const field = el => el instanceof HTMLInputElement || el instanceof HTMLSelectElement ||
    el instanceof HTMLTextAreaElement;
  const presses = el => el instanceof HTMLInputElement &&
    ["submit", "button", "reset", "image"].includes(el.type);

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
        // A list inside its own label is not part of its name: "Size", not "Size Small Medium Large".
        if (!label.querySelector("select")) return label.innerText;
        const copy = label.cloneNode(true);
        for (const list of copy.querySelectorAll("select")) list.remove();
        return copy.textContent;
      }).join(" ") : "");
    if (!clean(found) && presses(el)) found = el.type === "image" ? el.alt : el.value || el.type;
    if (!clean(found) && !field(el)) found = el.innerText || el.querySelector("img[alt]")?.alt;
    if (!clean(found)) found = el.getAttribute("placeholder") || el.getAttribute("title") ||
      el.getAttribute("name");
    return clean(found, 200);
  }

  // A form is a search when the page marks it as one, or when it has a single text field
  // and sends it in the address (spec section 8a).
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
    if (el instanceof HTMLInputElement && !["checkbox", "radio", "button", "reset"].includes(el.type))
      return "no";
    return "unsure";
  }

  // Fields that only the person fills in: passwords, card details and codes. The page's own word for a
  // field comes first, and its name after that, because many shops leave the first one out.
  function secret(el) {
    if (!(el instanceof HTMLInputElement)) return false;
    if (el.type === "password") return true;
    if (/(^|\s)(current-password|new-password|one-time-code|cc-(number|csc|exp|exp-month|exp-year))(\s|$)/i.test(el.autocomplete)) return true;
    return !["checkbox", "radio", "button", "submit", "reset", "image"].includes(el.type) &&
      /card.?(number|no\b)|credit.?card|security.?code|\bcv[cv]2?\b|one.?time.?(code|password)|\botp\b|verification.?code/i
        .test([name(el), el.name, el.id].join(" "));
  }

  // Whether something that can be ticked or chosen is: true, false, or undefined if it cannot be.
  function checked(el, kind) {
    if (el instanceof HTMLInputElement && (el.type === "checkbox" || el.type === "radio")) return el.checked;
    const said = el.getAttribute(kind === "tab" ? "aria-selected" : "aria-checked");
    if (["checkbox", "radio", "switch", "tab"].includes(kind) && said !== null) return said === "true";
  }

  // What a control belongs to: the nearest thing around it that the page itself has named.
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

  // Where a person would press to use a control, or nothing if they could not. A link that
  // wraps is pressed on its first piece. A tick box that the site hides and draws itself is
  // pressed on its visible label.
  const tickable = el => el instanceof HTMLInputElement && (el.type === "checkbox" || el.type === "radio");
  function place(el) {
    for (const shown of [el, ...(tickable(el) ? el.labels : [])]) {
      if (!visible(shown)) continue;
      const box = [...shown.getClientRects()].find(piece => piece.width >= 1 && piece.height >= 1);
      if (!box) continue;
      const x = box.left + box.width / 2, y = box.top + box.height / 2;
      if (x >= 0 && y >= 0 && x < innerWidth && y < innerHeight) {
        // Something lies over it, such as an open dialog.
        const hit = document.elementFromPoint(x, y);
        if (hit && shown !== hit && !shown.contains(hit) && el !== hit &&
            ![...(el.labels ?? [])].some(label => label.contains(hit))) continue;
      }
      return {shown, box};
    }
  }

  const nodes = new Map(), names = new Map(), pressed = new Map();
  const elements = [], text = [], boxes = {}, search = [];
  const complete = {text: true, elements: true, frames: true};
  // What is on the screen comes first, so that after a scroll the model is shown what the
  // person would see, and a long page does not use up the list before it gets there.
  const onScreen = box => box.bottom > 0 && box.top < innerHeight && box.right > 0 && box.left < innerWidth;
  const first = (list, box) => [...list.filter(each => onScreen(box(each))), ...list.filter(each => !onScreen(box(each)))];
  const controls = [];
  for (const el of document.querySelectorAll(CONTROLS)) {
    if (el.closest("[aria-hidden=true],[inert]")) continue;
    const where = place(el);
    if (where) controls.push({el, where});
  }
  for (const {el, where} of first(controls, each => each.where.box)) {
    const box = where.box;
    if (elements.length === 200) {
      complete.elements = false;
      break;
    }
    const ref = "e" + elements.length;
    const item = {ref, role: role(el), name: name(el), submits: submits(el),
      enabled: !el.disabled && el.getAttribute("aria-disabled") !== "true"};
    if (el instanceof HTMLTextAreaElement || (el instanceof HTMLInputElement && item.submits === "no"))
      item.filled = el.value !== "";
    if (secret(el)) item.secret = true;
    if (el instanceof HTMLSelectElement) {
      const opts = [...el.options].map(o => clean(o.textContent || o.label || o.value, 200)).filter(Boolean).slice(0, 50);
      if (opts.length) item.options = opts;
      // What the page itself put there may be told. What a person chose there is theirs (rule 6).
      const start = [...el.options].find(o => o.defaultSelected) ?? [...el.options].find(o => !o.disabled);
      const chosen = el.selectedOptions?.[0] === start ? start : undefined;
      const chosenText = chosen ? clean(chosen.textContent || chosen.label || chosen.value, 200) : "";
      if (chosenText) item.selected = chosenText;
    }
    const ticked = checked(el, item.role);
    if (ticked !== undefined) item.checked = ticked;
    if (el.form && searches(el.form) && (item.submits === "yes" || el instanceof HTMLInputElement)) search.push(ref);
    // Enter in a field that is in no form sends nothing by itself, and in a box of several lines it is a new line.
    else if (!item.secret && (el instanceof HTMLTextAreaElement ||
        (el instanceof HTMLInputElement && item.submits === "no" && !el.form))) search.push(ref);
    elements.push(item);
    nodes.set(ref, el);
    pressed.set(ref, where.shown);
    names.set(ref, item.name);
    const left = Math.max(0, box.left), top = Math.max(0, box.top);
    const right = Math.min(innerWidth, box.right), bottom = Math.min(innerHeight, box.bottom);
    if (right > left && bottom > top) boxes[ref] = [left, top, right - left, bottom - top];
  }

  // Two controls with one role and name: say what each belongs to, where the page says so.
  const alike = new Map();
  for (const item of elements) {
    const key = item.role + "\n" + item.name;
    alike.set(key, [...(alike.get(key) ?? []), item]);
  }
  for (const same of alike.values()) {
    if (same.length < 2) continue;
    for (const item of same) {
      const belongs = group(nodes.get(item.ref));
      if (belongs) item.group = belongs;
    }
  }

  // Text, gathered by the nearest ancestor that starts a line of its own.
  const inline = new Map();
  const flows = el => {
    if (!inline.has(el)) inline.set(el, /^(inline|contents)/.test(getComputedStyle(el).display));
    return inline.get(el);
  };
  const SKIP = "script,style,noscript,template,button,select,textarea,svg,[aria-hidden=true],[inert]";
  const blocks = new Map();
  const walker = document.createTreeWalker(document.body ?? document.documentElement, NodeFilter.SHOW_TEXT);
  for (let node; (node = walker.nextNode());) {
    const parent = node.parentElement;
    if (!/\S/.test(node.data) || !parent || parent.closest(SKIP) || !visible(parent)) continue;
    let block = parent;
    while (block !== document.body && block.parentElement && flows(block)) block = block.parentElement;
    blocks.set(block, (blocks.get(block) ?? "") + " " + node.data);
  }
  for (const [block, words] of first([...blocks], each => each[0].getBoundingClientRect())) {
    const heading = /^H([1-6])$/.exec(block.tagName);
    const kind = heading ? "heading" : {P: "paragraph", LI: "listitem", TD: "cell", TH: "cell"}[block.tagName] ?? "text";
    // A long block becomes several items, so that none of it is silently cut.
    for (let rest = clean(words); rest;) {
      if (text.length === 400) {
        complete.text = false;
        break;
      }
      let cut = rest.length <= 500 ? rest.length : rest.lastIndexOf(" ", 500);
      if (cut <= 0) cut = 500;
      const ref = "t" + text.length;
      text.push(heading ? {ref, role: kind, level: Number(heading[1]), text: rest.slice(0, cut)}
        : {ref, role: kind, text: rest.slice(0, cut)});
      nodes.set(ref, block);
      rest = rest.slice(cut).trim();
    }
  }

  // Frames from other sites are not read. A visible test for robots in one is a wall.
  let captcha = false;
  const frames = [];
  for (const frame of document.querySelectorAll("iframe")) {
    const box = frame.getBoundingClientRect();
    if (!visible(frame) || box.width < 30 || box.height < 30) continue;
    complete.frames = false;
    let from;
    try {
      from = new URL(frame.src);
    } catch {
      continue;
    }
    if (frames.length < 50) frames.push({id: "f-" + (frames.length + 1), origin: from.origin, readable: false});
    const google = /(^|\.)(google\.com|recaptcha\.net)$/.test(from.hostname) &&
      /\/recaptcha\/(api2|enterprise)\/(anchor|bframe)/.test(from.pathname) &&
      from.searchParams.get("size") !== "invisible";
    if (google || /(^|\.)hcaptcha\.com$/.test(from.hostname) || from.hostname === "challenges.cloudflare.com")
      captcha = true;
  }

  globalThis.peachPage = {id, nodes, names, pressed, name};
  return {
    url: location.href, title: document.title.slice(0, 500), ready: document.readyState,
    status: performance.getEntriesByType("navigation")[0]?.responseStatus ?? 0,
    width: innerWidth, height: innerHeight, captcha, text, elements, boxes, frames, complete, search
  };
}

/** Bring one thing from the last look into view and say where its middle is. */
export function locate(id, ref) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el) return {gone: "unavailable"};
  // Removed, replaced, hidden or renamed since the look: the look is out of date.
  // The thing a person would press: the control, or the label of a tick box the site hides.
  const shown = page.pressed.get(ref) ?? el;
  if (!el.isConnected || !shown.isConnected ||
      !shown.checkVisibility({visibilityProperty: true, opacityProperty: true}) ||
      (page.names.has(ref) && page.name(el) !== page.names.get(ref))) return {gone: "stale"};
  shown.scrollIntoView({block: "center", inline: "center", behavior: "instant"});
  const box = [...shown.getClientRects()].find(piece => piece.width >= 1 && piece.height >= 1);
  if (!box) return {gone: "stale"};
  const x = Math.min(innerWidth - 1, Math.max(0, box.left + box.width / 2));
  const y = Math.min(innerHeight - 1, Math.max(0, box.top + box.height / 2));
  const hit = document.elementFromPoint(x, y);
  const reaches = hit && (shown === hit || shown.contains(hit) || el === hit ||
    [...(el.labels ?? [])].some(label => label.contains(hit)));
  return reaches ? {x, y} : {gone: "covered"};
}

// The three below are sent to the page one at a time, as locate is, so each finds its control itself.

/** Where a link leads, for a page that is read without pressing the link. */
export function leads(id, ref) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el) return {gone: "unavailable"};
  if (!el.isConnected || (page.names.has(ref) && page.name(el) !== page.names.get(ref))) return {gone: "stale"};
  return el instanceof HTMLAnchorElement && /^https?:$/.test(el.protocol) ? {url: el.href} : {gone: "unavailable"};
}

/** Put the keyboard on a control, for a key that is meant for it. */
export function focus(id, ref) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el) return {gone: "unavailable"};
  if (!el.isConnected || (page.names.has(ref) && page.name(el) !== page.names.get(ref))) return {gone: "stale"};
  el.focus({preventScroll: false});
  return document.activeElement === el ? {} : {gone: "unavailable"};
}

/** What a field holds now, so the host can say whether the typing arrived as it was meant. */
export function holds(id, ref) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el) return {gone: "unavailable"};
  if (!el.isConnected || (page.names.has(ref) && page.name(el) !== page.names.get(ref))) return {gone: "stale"};
  return {value: String(el.value ?? el.textContent ?? "")};
}

/**
 * Choose an option of a list the browser draws itself. Its menu is not part of the page, so no
 * press can reach it: the option is set and the page is told, the way Playwright's selectOption
 * does it. These two events are the only input Peach makes that is not real.
 */
export function choose(id, ref, option) {
  const page = globalThis.peachPage;
  if (page?.id !== id) return {gone: "stale"};
  const el = page.nodes.get(ref);
  if (!el) return {gone: "unavailable"};
  if (!el.isConnected || (page.names.has(ref) && page.name(el) !== page.names.get(ref))) return {gone: "stale"};
  if (!(el instanceof HTMLSelectElement) || el.disabled) return {gone: "unavailable"};
  const plain = text => String(text ?? "").replace(/\s+/g, " ").trim().toLowerCase();
  const wanted = plain(option);
  const pick = [...el.options].find(each => !each.disabled && [each.textContent, each.label, each.value].some(text => plain(text) === wanted));
  if (!pick) return {gone: "unavailable"};
  if (!pick.selected) {
    pick.selected = true;
    el.dispatchEvent(new Event("input", {bubbles: true}));
    el.dispatchEvent(new Event("change", {bubbles: true}));
  }
  return {chosen: plain(el.selectedOptions[0]?.textContent) === plain(pick.textContent)};
}

/** Start noting what changes, just before the host acts. */
export function watch() {
  const seen = globalThis.peachWatch = {changes: 0, last: performance.now(), x: scrollX, y: scrollY, href: location.href};
  new MutationObserver(list => {
    seen.changes += list.length;
    seen.last = performance.now();
  }).observe(document, {subtree: true, childList: true, attributes: true, characterData: true});
  return true;
}

/** What has changed since watch(). */
export function watched() {
  const seen = globalThis.peachWatch;
  return {
    changes: seen.changes, quiet: performance.now() - seen.last, ready: document.readyState,
    moved: scrollX !== seen.x || scrollY !== seen.y, elsewhere: location.href !== seen.href
  };
}

(() => {
  if (window.__peachHost) return;
  const SECRET_RE = /(password|passcode|one[- ]?time|otp|pin\b|card[- ]?number|cvv|cvc|security[- ]?code)/i;
  const SECRET_AC = new Set(['current-password', 'new-password', 'one-time-code', 'cc-number', 'cc-csc', 'cc-exp']);
  const TEXT_TAGS = new Set(['H1', 'H2', 'H3', 'H4', 'H5', 'H6', 'P', 'LI', 'PRE', 'CAPTION', 'SUMMARY', 'TD', 'TH', 'DT', 'DD', 'FIGCAPTION', 'BLOCKQUOTE']);
  const IROLES = new Set(['button', 'link', 'textbox', 'searchbox', 'combobox', 'checkbox', 'radio', 'switch', 'tab', 'option', 'spinbutton']);
  const BARRIERS = new Set(['none', 'denied', 'missing', 'challenge', 'captcha', 'login', 'interstitial', 'unsupported', 'unknown']);
  const ST = { refs: new Map(), textRefs: new Map() };
  const clip = (s, n) => String(s || '').replace(/\s+/g, ' ').trim().slice(0, n);

  const containsDeep = (root, target) => { for (let c = target; c; c = c.parentNode || c.host || null) if (c === root) return true; return false; };
  const isVisible = (el) => {
    if (!el || el.nodeType !== 1 || el.hidden || el.getAttribute('aria-hidden') === 'true') return false;
    const s = getComputedStyle(el); if (!s || s.display === 'none' || s.visibility === 'hidden' || parseFloat(s.opacity) === 0) return false;
    const r = el.getBoundingClientRect(); return r.width > 0.5 && r.height > 0.5;
  };
  const overlayRoot = (node) => {
    for (let c = node; c && c.nodeType === 1; c = c.parentElement || c.getRootNode?.().host || null) {
      const s = getComputedStyle(c), r = c.getAttribute('role') || '';
      const modal = c.tagName === 'DIALOG' || c.getAttribute('aria-modal') === 'true' || r === 'dialog' || r === 'alertdialog';
      if (modal && (c.tagName === 'DIALOG' || c.getAttribute('aria-modal') === 'true' || s.position === 'fixed' || s.position === 'absolute')) return c;
      if (s.position === 'fixed') {
        const b = c.getBoundingClientRect();
        if (parseFloat(s.zIndex) > 0 || (b.width >= window.innerWidth * 0.5 && b.height >= window.innerHeight * 0.25)) return c;
      }
    }
    return null;
  };
  const deepPoint = (x, y) => {
    let hit = document.elementFromPoint(x, y);
    while (hit?.shadowRoot) { const i = hit.shadowRoot.elementFromPoint(x, y); if (!i || i === hit) break; hit = i; }
    return hit;
  };
  const isOccluded = (el, r) => {
    const vw = window.innerWidth || 1280, vh = window.innerHeight || 800;
    if (!r || r.bottom <= 0 || r.top >= vh || r.right <= 0 || r.left >= vw) return false;
    const hit = deepPoint(Math.min(Math.max(r.left + r.width / 2, 1), vw - 1), Math.min(Math.max(r.top + r.height / 2, 1), vh - 1));
    if (!hit || hit === el || containsDeep(el, hit) || containsDeep(hit, el)) return false;
    const ov = overlayRoot(hit);
    return !!(ov && !containsDeep(ov, el));
  };
  const roleOf = (el) => {
    const a = (el.getAttribute('role') || '').toLowerCase(); if (IROLES.has(a)) return a;
    const t = el.tagName;
    if (t === 'A' && el.hasAttribute('href')) return 'link';
    if (t === 'BUTTON') return 'button';
    if (t === 'SELECT') return 'combobox';
    if (t === 'TEXTAREA') return 'textbox';
    if (t === 'INPUT') {
      const ty = (el.type || 'text').toLowerCase(); if (ty === 'hidden') return null;
      if (['submit', 'button', 'reset'].includes(ty)) return 'button';
      return ty === 'checkbox' ? 'checkbox' : ty === 'radio' ? 'radio' : ty === 'search' ? 'searchbox' : ty === 'number' ? 'spinbutton' : 'textbox';
    }
    return null;
  };
  const labelFor = (el) => {
    const al = el.getAttribute('aria-label'); if (al) return clip(al, 500);
    const lb = el.getAttribute('aria-labelledby');
    if (lb) { const s = clip(lb.split(/\s+/).map(id => document.getElementById(id)?.textContent || '').join(' '), 500); if (s) return s; }
    if (el.id) { const l = document.querySelector(`label[for="${CSS.escape(el.id)}"]`); if (l && clip(l.textContent, 500)) return clip(l.textContent, 500); }
    const pl = el.closest('label');
    if (pl) { const cl = pl.cloneNode(true); cl.querySelectorAll('input,select,textarea,button').forEach(n => n.remove()); const t = clip(cl.textContent, 500); if (t) return t; }
    if (el.tagName === 'INPUT' && ['button', 'submit', 'reset'].includes((el.type || '').toLowerCase())) return clip(el.value || el.title, 500);
    if (['INPUT', 'TEXTAREA', 'SELECT'].includes(el.tagName)) return clip(el.getAttribute('placeholder') || el.title || el.name, 500);
    return clip(el.innerText || el.textContent || el.title, 500);
  };
  const isSecret = (el, name) => (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA') && (
    (el.type || '').toLowerCase() === 'password' || SECRET_AC.has((el.getAttribute('autocomplete') || '').toLowerCase().trim()) || SECRET_RE.test(`${name} ${el.name || ''} ${el.id || ''}`)
  );
  const groupOf = (el) => {
    for (let c = el.parentElement; c && c !== document.body; c = c.parentElement) {
      if (['ARTICLE', 'SECTION', 'FIELDSET', 'TR', 'ASIDE', 'DIALOG'].includes(c.tagName) || ['group', 'region', 'dialog'].includes(c.getAttribute('role') || '')) {
        const al = clip(c.getAttribute('aria-label'), 500); if (al) return al;
        const hd = c.querySelector(':scope > legend, :scope > h1, :scope > h2, :scope > h3, :scope > h4');
        if (hd && !hd.contains(el) && clip(hd.textContent, 500)) return clip(hd.textContent, 500);
      }
    }
    return null;
  };
  const isSearchForm = (f) => !!f && ((f.getAttribute('role') || '').toLowerCase() === 'search' || (
    (f.getAttribute('method') || 'get').toLowerCase() === 'get' && f.querySelectorAll('input:not([type=hidden]):not([type=submit]):not([type=button])').length === 1
  ));
  const submitsOf = (el, role) => {
    if (role === 'link') { const h = (el.getAttribute('href') || '').trim(); return (!h || h === '#' || h.toLowerCase().startsWith('javascript:')) ? 'unsure' : 'no'; }
    if (role === 'button') { const t = (el.getAttribute('type') || (el.tagName === 'BUTTON' && el.form ? 'submit' : 'button')).toLowerCase(); return (t === 'submit' && el.form) ? 'yes' : 'unsure'; }
    return 'no';
  };
  const walkDOM = (root, fn) => {
    const stack = [root];
    while (stack.length) {
      const n = stack.pop(); if (!n) continue;
      if (n.nodeType === 1) {
        if (n.hidden || n.getAttribute('aria-hidden') === 'true') continue;
        const s = getComputedStyle(n); if (s && (s.display === 'none' || s.visibility === 'hidden' || parseFloat(s.opacity) === 0)) continue;
        fn(n);
        if (n.shadowRoot) for (let i = n.shadowRoot.children.length - 1; i >= 0; i--) stack.push(n.shadowRoot.children[i]);
      }
      if (n.children) for (let i = n.children.length - 1; i >= 0; i--) stack.push(n.children[i]);
    }
  };
  const vDist = (r) => { const vh = window.innerHeight || 800; return (r.bottom >= 0 && r.top <= vh) ? 0 : (r.top > vh ? r.top - vh : -r.bottom); };

  function extract() {
    ST.refs.clear(); ST.textRefs.clear();
    const rawEls = [], rawTxts = [], frames = [], seen = new Set(); let framesOk = true;
    walkDOM(document.body || document.documentElement, (el) => {
      if (el.tagName === 'IFRAME') {
        if (!isVisible(el)) return;
        let origin = 'null', readable = false;
        try { origin = new URL(el.getAttribute('src') || '', location.href).origin; } catch {}
        try { readable = !!(el.contentDocument && el.contentDocument.body); } catch { readable = false; }
        if (!readable) framesOk = false;
        frames.push({ id: `f-${frames.length + 1}`, origin, readable }); return;
      }
      const role = roleOf(el);
      if (role) {
        if (!isVisible(el)) return;
        const rect = el.getBoundingClientRect(); if (isOccluded(el, rect)) return;
        const name = labelFor(el), enabled = !el.disabled && el.getAttribute('aria-disabled') !== 'true';
        const item = { role, name, enabled, submits: submitsOf(el, role) };
        if (['textbox', 'searchbox', 'spinbutton'].includes(role)) { item.filled = Boolean(el.value?.length); if (isSecret(el, name)) item.secret = true; }
        if (['checkbox', 'radio', 'switch', 'tab', 'option'].includes(role)) item.checked = typeof el.checked === 'boolean' ? el.checked : el.getAttribute('aria-checked') === 'true';
        if (el.tagName === 'SELECT') {
          item.options = [...el.options].slice(0, 200).map(o => clip(o.textContent || o.value, 200));
          const sel = el.options[el.selectedIndex]; if (sel) item.selected = clip(sel.textContent || sel.value, 200);
        }
        const g = groupOf(el); if (g) item.group = g;
        rawEls.push({ el, item, rect, dist: vDist(rect), isSearch: isSearchForm(el.form || el.closest('form')), href: role === 'link' ? el.href : null }); return;
      }
      if (el.tagName === 'TR') {
        if (!isVisible(el) || el.querySelector('table,h1,h2,h3,h4,h5,h6,p,li,article,section')) return;
        const rect = el.getBoundingClientRect(); if (isOccluded(el, rect)) return;
        const cells = [...el.children].filter(c => (c.tagName === 'TH' || c.tagName === 'TD') && isVisible(c)).map(c => clip(c.innerText || c.textContent, 240)).filter(Boolean);
        if (!cells.length) return;
        const txt = clip(cells.length === 2 ? `${cells[0]}: ${cells[1]}` : cells.join(' | '), 500);
        if (!txt || seen.has(txt)) return; seen.add(txt);
        rawTxts.push({ el, item: { role: 'listitem', text: txt }, dist: vDist(rect) });
        return;
      }
      const ar = (el.getAttribute('role') || '').toLowerCase();
      if (TEXT_TAGS.has(el.tagName) || ar === 'status' || ar === 'alert') {
        if ((el.tagName === 'TD' || el.tagName === 'TH') && el.parentElement?.tagName === 'TR' && !el.parentElement.querySelector('table,h1,h2,h3,h4,h5,h6,p,li,article,section')) return;
        if (!isVisible(el) || el.querySelector('h1,h2,h3,h4,h5,h6,p,li,table,article,section')) return;
        const rect = el.getBoundingClientRect(); if (isOccluded(el, rect)) return;
        const txt = clip(el.innerText || el.textContent, 500); if (!txt || seen.has(txt)) return; seen.add(txt);
        const isH = /^H[1-6]$/.test(el.tagName);
        const item = { role: isH ? 'heading' : (ar === 'alert' ? 'alert' : ar === 'status' ? 'status' : el.tagName === 'LI' ? 'listitem' : 'paragraph'), text: txt };
        if (isH) item.level = parseInt(el.tagName[1], 10);
        rawTxts.push({ el, item, dist: vDist(rect) });
      }
    });
    rawEls.sort((a, b) => a.dist - b.dist); rawTxts.sort((a, b) => a.dist - b.dist);
    const elements = [], searchRefs = [], linkUrls = {}, boxes = {}, text = [];
    rawEls.slice(0, 200).forEach((e, i) => {
      const ref = `e${i}`; e.item.ref = ref; elements.push(e.item); ST.refs.set(ref, { el: e.el, role: e.item.role, name: e.item.name });
      if (e.isSearch) searchRefs.push(ref); if (e.href) linkUrls[ref] = e.href;
      boxes[ref] = [Math.max(0, Math.round(e.rect.left)), Math.max(0, Math.round(e.rect.top)), Math.max(0, Math.round(e.rect.width)), Math.max(0, Math.round(e.rect.height))];
    });
    rawTxts.slice(0, 400).forEach((t, i) => { const ref = `t${i}`; t.item.ref = ref; text.push(t.item); ST.textRefs.set(ref, t.el); });
    let siteTools = []; const ts = document.getElementById('peach-site-tools');
    if (ts?.textContent) { try { const p = JSON.parse(ts.textContent); if (Array.isArray(p)) siteTools = p; } catch {} }
    const bAttr = (document.body?.dataset?.peachBarrier || '').toLowerCase();
    return {
      url: location.href, title: clip(document.title, 500), barrierKind: BARRIERS.has(bAttr) ? bAttr : 'none',
      text, elements, frames, siteTools, searchRefs, linkUrls, boxes, hasSecrets: elements.some(e => e.secret === true),
      viewport: { width: Math.max(1, Math.round(window.innerWidth || 1280)), height: Math.max(1, Math.round(window.innerHeight || 800)) },
      complete: { text: rawTxts.length <= 400, elements: rawEls.length <= 200, frames: framesOk },
    };
  }

  const resolveRef = (ref) => {
    const rec = ST.refs.get(ref);
    if (!rec?.el?.isConnected || roleOf(rec.el) !== rec.role || labelFor(rec.el) !== rec.name) return { error: 'stale' };
    return (rec.el.disabled || rec.el.getAttribute('aria-disabled') === 'true') ? { error: 'unavailable' } : { el: rec.el, rec };
  };
  const fp = () => `${location.href}|${document.title}|${(document.body?.innerText || '').slice(0, 2000)}|` +
    [...document.querySelectorAll('input,select,textarea,button')].slice(0, 60).map(e => `${e.disabled}:${e.checked}:${e.selectedIndex}:${(e.value || '').length}`).join(',');

  function performStep(s) {
    if (s.action === 'read') { const el = ST.textRefs.get(s.ref) || ST.refs.get(s.ref)?.el; return el?.isConnected ? { result: 'applied', effect: 'none', output: clip(el.innerText || el.textContent, 8000) } : { result: 'failed', effect: 'none' }; }
    if (s.action === 'scroll') {
      const y0 = window.scrollY;
      if (s.ref) { const el = ST.refs.get(s.ref)?.el || ST.textRefs.get(s.ref); if (!el?.isConnected) return { result: 'failed', effect: 'none' }; el.scrollIntoView({ block: 'center' }); }
      else window.scrollBy(0, (s.by === '-page' ? -1 : 1) * Math.round((window.innerHeight || 800) * 0.85));
      return { result: 'applied', effect: window.scrollY !== y0 ? 'scrolled' : 'none' };
    }
    if (s.action === 'hover') { const r = resolveRef(s.ref); if (r.error) return { result: 'failed', effect: 'none' }; r.el.dispatchEvent(new MouseEvent('mouseover', { bubbles: true })); return { result: 'applied', effect: 'changed' }; }
    if (s.action === 'click') {
      let t = null;
      if (s.ref) { const r = resolveRef(s.ref); if (r.error) return { result: 'failed', effect: 'none' }; t = r.el; }
      else if (Array.isArray(s.at) && s.at.length === 2) t = deepPoint(s.at[0], s.at[1]);
      if (!t) return { result: 'failed', effect: 'none' };
      const f0 = fp(), u0 = location.href; t.scrollIntoView({ block: 'nearest' }); t.focus?.(); t.click();
      return { result: 'applied', effect: location.href !== u0 ? 'navigated' : (fp() !== f0 ? 'changed' : 'none') };
    }
    if (s.action === 'type') {
      const r = resolveRef(s.ref); if (r.error || isSecret(r.el, r.rec.name)) return { result: 'failed', effect: 'none' };
      r.el.focus(); const val = s.clear ? String(s.text || '') : `${r.el.value || ''}${s.text || ''}`;
      const set = Object.getOwnPropertyDescriptor(r.el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype, 'value')?.set;
      if (set) set.call(r.el, val); else r.el.value = val;
      r.el.dispatchEvent(new Event('input', { bubbles: true })); r.el.dispatchEvent(new Event('change', { bubbles: true }));
      return { result: 'applied', effect: 'changed', matches: r.el.value === val };
    }
    if (s.action === 'select') {
      const r = resolveRef(s.ref); if (r.error || r.el.tagName !== 'SELECT') return { result: 'failed', effect: 'none' };
      const w = String(s.option || '').trim();
      let idx = [...r.el.options].findIndex(o => clip(o.textContent, 200) === w || o.value === w);
      if (idx < 0) idx = [...r.el.options].findIndex(o => clip(o.textContent, 200).toLowerCase() === w.toLowerCase());
      if (idx < 0) return { result: 'failed', effect: 'none' };
      const ch = r.el.selectedIndex !== idx; r.el.selectedIndex = idx;
      r.el.dispatchEvent(new Event('input', { bubbles: true })); r.el.dispatchEvent(new Event('change', { bubbles: true }));
      return { result: 'applied', effect: ch ? 'changed' : 'none' };
    }
    if (s.action === 'press') {
      let t = document.activeElement || document.body;
      if (s.ref) { const r = resolveRef(s.ref); if (r.error || isSecret(r.el, r.rec.name)) return { result: 'failed', effect: 'none' }; t = r.el; t.focus(); }
      const f0 = fp(), u0 = location.href, m = new Set(s.modifiers || []);
      const ki = { key: s.key, bubbles: true, shiftKey: m.has('shift'), ctrlKey: m.has('ctrl'), altKey: m.has('alt'), metaKey: m.has('meta') };
      t.dispatchEvent(new KeyboardEvent('keydown', ki)); t.dispatchEvent(new KeyboardEvent('keyup', ki));
      if (s.key === 'Enter' || s.key === ' ') {
        const ro = roleOf(t);
        if (['button', 'link', 'checkbox'].includes(ro)) t.click();
        else if (s.key === 'Enter' && t.form) t.form.requestSubmit ? t.form.requestSubmit() : t.form.submit();
      }
      return { result: 'applied', effect: location.href !== u0 ? 'navigated' : (fp() !== f0 ? 'changed' : 'none') };
    }
    return { result: 'failed', effect: 'none' };
  }
  window.__peachHost = { extract, performStep };
})();

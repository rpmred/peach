// Positive-control in-band prototype interceptor.
// Self-contained Hyperion-style descriptor interception pattern: no npm dependency.
(() => {
  "use strict";

  const hookLog = [];
  window.__INBAND_HOOK_LOG__ = hookLog;

  const nativeToString = Function.prototype.toString;
  const cloakedSources = new WeakMap();

  // Attempt the common in-band cloak: wrapped functions report the original source.
  const wrappedToString = {
    toString() {
      if (cloakedSources.has(this)) {
        return cloakedSources.get(this);
      }
      return Reflect.apply(nativeToString, this, []);
    },
  }.toString;

  cloakedSources.set(wrappedToString, Reflect.apply(nativeToString, nativeToString, []));
  Object.defineProperty(Function.prototype, "toString", {
    value: wrappedToString,
    writable: true,
    enumerable: false,
    configurable: true,
  });

  function hookGetter(proto, prop, label) {
    const desc = Object.getOwnPropertyDescriptor(proto, prop);
    if (!desc || typeof desc.get !== "function") return false;

    const origGet = desc.get;
    // Object-method shorthand does not add `.prototype` to this getter.
    const aspectGetter = {
      get() {
        hookLog.push({ kind: "get", target: label, prop, ts: performance.now() });
        return Reflect.apply(origGet, this, []);
      },
    }.get;

    cloakedSources.set(aspectGetter, Reflect.apply(nativeToString, origGet, []));
    Object.defineProperty(proto, prop, {
      get: aspectGetter,
      set: desc.set,
      enumerable: desc.enumerable,
      configurable: desc.configurable,
    });
    return true;
  }

  function hookMethod(proto, prop, label) {
    const desc = Object.getOwnPropertyDescriptor(proto, prop);
    if (!desc || typeof desc.value !== "function") return false;

    const origFn = desc.value;
    const aspectMethod = {
      [prop](...args) {
        hookLog.push({ kind: "call", target: label, prop, ts: performance.now() });
        return Reflect.apply(origFn, this, args);
      },
    }[prop];

    cloakedSources.set(aspectMethod, Reflect.apply(nativeToString, origFn, []));
    Object.defineProperty(proto, prop, {
      value: aspectMethod,
      writable: desc.writable,
      enumerable: desc.enumerable,
      configurable: desc.configurable,
    });
    return true;
  }

  // Representative main-realm detector targets. Child realms remain untouched.
  hookGetter(Navigator.prototype, "userAgent", "Navigator.prototype");
  hookGetter(Navigator.prototype, "webdriver", "Navigator.prototype");
  hookGetter(Navigator.prototype, "hardwareConcurrency", "Navigator.prototype");
  hookMethod(HTMLCanvasElement.prototype, "toDataURL", "HTMLCanvasElement.prototype");
  hookMethod(Document.prototype, "createElement", "Document.prototype");
})();

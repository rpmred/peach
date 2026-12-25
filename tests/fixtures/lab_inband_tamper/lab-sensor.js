// Simulated anti-tamper + multi-context fingerprint collector for the loopback lab.
// The same script runs on the clean and in-band hooked pages.
(async () => {
  "use strict";

  const tamperSignals = [];

  // 1. Descriptor metadata check: native WebIDL getters are named "get <prop>".
  const uaDesc = Object.getOwnPropertyDescriptor(Navigator.prototype, "userAgent");
  if (!uaDesc || typeof uaDesc.get !== "function") {
    tamperSignals.push("missing_navigator_ua_getter");
  } else {
    if ("prototype" in uaDesc.get) {
      tamperSignals.push("getter_has_prototype_property");
    }
    if (uaDesc.get.name !== "get userAgent") {
      tamperSignals.push(`unexpected_getter_name:${uaDesc.get.name}`);
    }
  }

  // 2. Same-origin clean-realm iframe check. Child realms have fresh intrinsic prototypes.
  const sandboxFrame = document.createElement("iframe");
  sandboxFrame.style.display = "none";
  document.documentElement.appendChild(sandboxFrame);
  const cleanWin = sandboxFrame.contentWindow;

  if (!cleanWin || !cleanWin.Function || !cleanWin.Function.prototype.toString) {
    tamperSignals.push("clean_realm_unavailable");
  } else {
    const cleanToString = cleanWin.Function.prototype.toString;
    if (uaDesc && typeof uaDesc.get === "function") {
      const rawUaSource = cleanToString.call(uaDesc.get);
      if (!String(rawUaSource).includes("[native code]")) {
        tamperSignals.push("cross_realm_tostring_non_native_ua_getter");
      }
    }
    const mainToStringSource = cleanToString.call(Function.prototype.toString);
    if (!String(mainToStringSource).includes("[native code]")) {
      tamperSignals.push("cross_realm_tostring_cloaked_function_tostring");
    }
  }

  // 3. Call-stack leakage check: native binding rejects an illegal receiver through wrappers.
  try {
    HTMLCanvasElement.prototype.toDataURL.call({});
  } catch (error) {
    const stack = error && typeof error.stack === "string" ? error.stack : "";
    if (stack.includes("inband-aspect-hook.js")) {
      tamperSignals.push("wrapper_script_leaked_in_error_stack");
    }
  }

  // 4. Clean-realm escape read: bypasses main-window Navigator.prototype wrappers.
  let cleanRealmWebdriver = null;
  if (cleanWin) {
    try {
      cleanRealmWebdriver = cleanWin.navigator.webdriver;
    } catch (error) {
      tamperSignals.push("clean_realm_webdriver_read_failed");
    }
  }
  sandboxFrame.remove();

  // Model a commercial collector's early bailout when any in-band tamper is detected.
  const earlyBailout = tamperSignals.length > 0;
  let fingerprintStage = { executed: false };

  if (!earlyBailout) {
    // Phase 2: full fingerprint probes only when integrity checks pass.
    const canvas = document.createElement("canvas");
    canvas.width = 120;
    canvas.height = 30;
    const ctx = canvas.getContext("2d");
    if (!ctx) throw new Error("canvas 2d context unavailable");
    ctx.font = "14px monospace";
    ctx.fillText("peach-lab-probe", 4, 20);
    const canvasSample = canvas.toDataURL().slice(0, 48);

    // Inline Blob Worker: a separate V8 isolate with its own navigator object.
    const workerResult = await new Promise((resolve) => {
      const blob = new Blob(
        [
          `self.postMessage({
             platform: self.navigator.platform,
             cores: self.navigator.hardwareConcurrency
           });`,
        ],
        { type: "application/javascript" }
      );
      const url = URL.createObjectURL(blob);
      const worker = new Worker(url);
      let settled = false;
      const finish = (value) => {
        if (settled) return;
        settled = true;
        clearTimeout(timer);
        URL.revokeObjectURL(url);
        worker.terminate();
        resolve(value);
      };
      const timer = setTimeout(() => finish({ workerError: "timeout" }), 3000);
      worker.onmessage = (event) => finish(event.data);
      worker.onerror = () => finish({ workerError: "worker_error" });
    });

    fingerprintStage = {
      executed: true,
      userAgent: navigator.userAgent,
      languages: navigator.languages,
      cores: navigator.hardwareConcurrency,
      cleanRealmWebdriver,
      canvasSample,
      workerResult,
    };
  }

  const hookLog = Array.isArray(window.__INBAND_HOOK_LOG__)
    ? window.__INBAND_HOOK_LOG__
    : [];
  const payload = {
    schema: "peach.lab.sensor.v1",
    tampered: earlyBailout,
    tamperSignals,
    cleanRealmWebdriver,
    fingerprintStage,
    inbandHookEventsObserved: hookLog.length,
    inbandHookTargetsObserved: [
      ...new Set(hookLog.map((entry) => `${entry.kind}:${entry.target}.${entry.prop}`)),
    ],
    inbandHookObservedMainNavigatorWebdriver: hookLog.some(
      (entry) => entry.target === "Navigator.prototype" && entry.prop === "webdriver"
    ),
  };

  // Deterministic ground truth in DOM and in a POST beacon captured at the transport boundary.
  document.documentElement.dataset.sensorResult = JSON.stringify(payload);
  // Expose an explicit outcome marker for a simple differential assertion.
  window.__PEACH_LAB_RESULT__ = payload;

  try {
    await fetch("/lab/beacon", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
      keepalive: true,
    });
  } catch (error) {
    document.documentElement.dataset.beaconError = String(error && error.message ? error.message : error);
  }
})();

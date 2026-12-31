import type { GlicBrowserHost, GlicHostConnection } from "./types";

declare global {
  interface Window {
    __peachGlicHost?: GlicBrowserHost;
  }
}

export function detectGlicHost(): GlicHostConnection {
  const host = window.__peachGlicHost ?? null;
  return {
    connected: host !== null,
    host,
  };
}

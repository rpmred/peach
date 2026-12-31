# `peach-core/dom-ai-bridge`

Rewires Chromium's `chrome/browser/ai/` (`AIManagerKeyedService` / `on_device_model`, following Electron's `registerLocalAIHandler` pattern) so third-party website calls to `window.LanguageModel` and `navigator.modelContext` (WebMCP) execute through Peach's Service Mesh instead of dead-ending on missing Gemini Nano weights.

- **Belongs here:** C++/Mojo bridge from `chrome/browser/ai/` to `peach-core/service-mesh/`, origin isolation, WebMCP tool exposure into `actor-adapter/`.
- **Forbidden here:** Exposing private user `chrome://skills`, cookies, or cross-origin page data to web pages.

# `peach-panel/glic-bridge`

Typed TypeScript bridge between `peach-panel/app/` and Chromium's `chrome/browser/resources/glic/glic_api/glic_api.ts` + `peach-core/service-mesh/`.

- **Belongs here:** Generated/typed `glic_api` client wrappers, tab-context subscriptions, skill invocation dispatch, approval/receipt event wiring.
- **Forbidden here:** UI components, prompt templates, or direct `chrome.tabs` extension hacks.

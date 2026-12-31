# `peach-core/actor-adapter`

Thin C++/Mojo translation seam between Chromium's native observation/actuation stack and `peach-code/` v2 schemas.

- **Inbound:** Converts `ai_page_content.mojom` (`AnnotatedPageContent`) into `ObservationMessage` with stable `content_node_id`s.
- **Outbound:** Converts `HostGuard`-approved `ProposalMessage`s into `chrome/browser/actor/tools/` requests (`ClickTool`, `TypeTool`, `SelectTool`, `AttemptFormFillingTool`, `LoadAndExtractContentTool`, WebMCP `ScriptTool`, `ObservationDelayController`).
- **Forbidden here:** Custom JS DOM scraping (`page.js`), synthetic JS clicks, or executing any `ToolRequest` without a `HostGuard` pass.

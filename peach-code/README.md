# peach-code

This directory is the shared data contract. A browser and an agent can consume the [v1 schema](observation-v1.schema.json) and [decision examples](examples.json) independently. No provider API, transport or browser engine is required.

## Observation rules

* Issue a fresh opaque `id` for every observation, even on the same page. Keep the actual tab, document, URL and node bindings in the browser. A reference is unique within one observation. Duplicate labels are allowed. Producers must reject duplicate references.
* A `live` observation may offer `scrollToHeading`. A `preview` represents an isolated, completed read. It has no active document, action references or capabilities. Opening its source is a separate user decision.
* Labels, titles and excerpts are untrusted page text. The schema excludes input values, source, cookies, browser handles and URLs as separate fields. Text can itself contain private data. The host controls disclosure. A schema match never grants permission to share.
* The host serializes updates per surface. Reject unknown versions, ignore results from superseded requests and revoke references immediately when control changes. JSON Schema checks the shape. The browser enforces identity and lifetime.
* A heading proposal consists of the observation ID and heading ref. A missing or superseded observation returns `stale`. A missing capability or unresolved reference returns `unavailable`. A matching proposal returns `ready`. Only the host can execute it. Desktop reports `applied` once it calls scroll on the original element, or returns `stale` or `unavailable`. Never replay an old action against a fresh observation.

## Extending the contract

Add a capability only with a concrete browser operation and examples covering success, stale state and refusal. Use a new version for incompatible changes. Version 2 is a [draft](spec-v2-draft.md), and nothing implements it yet. Keep model-specific tools and prompts outside this directory.

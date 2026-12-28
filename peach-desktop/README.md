# peach-desktop

The existing [Chrome extension](../src/peach/extension/), [native messaging host](../src/peach/companion.py) and [isolated reader](../src/peach/reader.py) ship from their current Python package paths. This keeps the unpacked extension and release loader working.

[observation.js](../src/peach/extension/observation.js) produces the two [observation types](../peach-code/README.md) and checks proposals locally. [browser.js](../src/peach/extension/browser.js) holds Chrome-specific operations. The panel sends only script metadata for inspection. It never forwards the live observation to the native host or an agent. Desktop and Kotlin independently exercise the same examples.

The panel reviews a single user-selected tab. A heading click checks the current review, active tab, Chrome document, URL, original element and displayed label before scrolling. A review is a snapshot. Changes elsewhere on a dynamic page can still require another review.

The isolated reader remains separate. Its previews have no live control surface. The user can open a fresh visit in Chrome. Live agent takeover and multi-tab ownership remain future work.

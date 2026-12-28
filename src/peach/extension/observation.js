"use strict";

// Browser observations are local data, separate from Chrome's execution targets
// and the script metadata sent to the native host. See peach-code/observation-v1.schema.json.
function liveObservation(id, labels) {
  const headings = labels.flatMap((text, index) => text ? [{ref: String(index), text}] : []);
  return {
    version: 1, id, kind: "live", headings,
    capabilities: headings.length ? ["scrollToHeading"] : []
  };
}

function previewObservation(result) {
  return {
    version: 1, id: crypto.randomUUID(), kind: "preview", capabilities: [],
    title: result.title, excerpt: result.preview,
    headings: result.headings.map(text => ({text}))
  };
}

function checkHeading(page, id, ref) {
  if (!page || page.id !== id) return "stale";
  if (page.version !== 1 || page.kind !== "live" ||
      !page.capabilities.includes("scrollToHeading") ||
      page.headings.filter(h => h.ref === ref).length !== 1) return "unavailable";
  return "ready";
}

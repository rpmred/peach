// What every engine of the test bed is asked to do. See ../README.md.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const http = require("node:http");
const path = require("node:path");
const {app} = require("electron");
const {ElectronPage} = require("./page.js");

// What a page can tell: whether a click was real, and its own height at load and at each change.
const report = `<script>addEventListener('click', e => navigator.sendBeacon('/clicked?trusted=' + e.isTrusted + '&on=' + location.pathname), true);
navigator.sendBeacon('/height?at=load&is=' + innerHeight + '&on=' + location.pathname);
addEventListener('resize', () => navigator.sendBeacon('/height?at=resize&is=' + innerHeight + '&on=' + location.pathname));
window.found = typeof collect + ' ' + typeof peachPage;</script>`;
const pages = {
  "/": "<!doctype html><meta charset=utf-8><title>Parcel office</title><h1>Parcel office</h1>"
    + "<p>We keep your parcels safe.</p><a href='/hours'>Opening hours</a>" + report,
  "/hours": "<!doctype html><meta charset=utf-8><title>Opening hours</title><h1>Opening hours</h1>"
    + "<p>Weekdays 9 to 5.</p>" + report
};
const sleep = ms => new Promise(done => setTimeout(done, ms));

async function check() {
  const seen = [];
  const site = http.createServer((request, response) => {
    seen.push(`${request.method} ${request.url}`);
    const body = pages[request.url];
    request.resume();
    if (body === undefined) return response.writeHead(204).end();
    response.writeHead(200, {"Content-Type": "text/html; charset=utf-8"}).end(body);
  });
  await new Promise(done => site.listen(0, "127.0.0.1", done));
  const address = `http://127.0.0.1:${site.address().port}`;

  const reader = fs.readFileSync(path.join(__dirname, "../../../src/peach/extension/page.js"), "utf8");
  const page = new ElectronPage(reader);
  assert.equal(await page.open(address + "/"), undefined);
  assert.equal(page.status, 200);

  // The same page.js that the Chrome host uses reads this page.
  const read = await page.run('collect("o-1")');
  assert.equal(read.title, "Parcel office");
  const links = read.elements.filter(element => element.name === "Opening hours");
  assert.equal(links.length, 1);
  assert.equal(links[0].role, "link");
  assert.equal(links[0].submits, "no");
  assert.ok(read.text.some(block => block.text === "We keep your parcels safe."), JSON.stringify(read.text));

  // The page's own scripts cannot see the reader or what it keeps.
  assert.equal(
    await page.asThePage("window.found + ' ' + typeof collect + ' ' + typeof peachPage"),
    "undefined undefined undefined undefined"
  );

  // A press at the place the reader names is real input to the page, and the link is followed.
  const spot = await page.run(`locate("o-1", ${JSON.stringify(links[0].ref)})`);
  page.press(spot.x, spot.y);
  for (let i = 0; i < 100 && !seen.includes("GET /hours"); i++) await sleep(100);
  await sleep(1000);
  const state = JSON.stringify({
    spot, windowFocused: page.window.isFocused(), visible: page.window.isVisible(),
    pageFocused: await page.asThePage("document.hasFocus()"),
    under: await page.asThePage(`document.elementFromPoint(${spot.x}, ${spot.y})?.tagName ?? "nothing"`)
  });
  assert.ok(seen.includes("GET /hours"), seen.join(" | ") + " " + state);
  assert.ok(seen.includes("POST /clicked?trusted=true&on=/"), seen.join(" | "));

  // Rule 11: the page saw no change of its own height while it was read and pressed.
  assert.ok(!seen.some(line => line.includes("at=resize")), seen.join(" | "));

  // Not pass or fail: what this engine tells a page about itself, for the test bed's record.
  console.log("ENGINE REPORT " + JSON.stringify({
    engine: "electron",
    userAgent: await page.asThePage("navigator.userAgent"),
    webdriver: await page.asThePage("String(navigator.webdriver)"),
    heights: seen.filter(line => line.includes("/height?")).join(" ")
  }));
  page.close();
  site.close();
}

app.whenReady().then(check).then(
  () => { console.log("PASSED"); app.exit(0); },
  error => { console.error("FAILED", error); app.exit(1); }
);

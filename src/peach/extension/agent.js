// The "Ask Peach" part of the panel: one task at a time, shown as it happens.
import {Session, models} from "./host.js";

const ui = Object.fromEntries([...document.querySelectorAll("[id]")].map(node => [node.id, node]));
let session, asked, model, helper;

function line(parent, tag, text) {
  const node = document.createElement(tag);
  node.textContent = text;
  parent.append(node);
  return node;
}

function update() {
  ui.begin.disabled = !!session || !model;
  ui.halt.disabled = !session;
  ui.answerForm.hidden = !asked;
}

async function connect(address, key, wanted, helperAddress = "", helperKey = "", wantedHelper) {
  model = helper = null;
  ui.modelName.replaceChildren();
  ui.modelName.disabled = true;
  ui.helperName.replaceChildren();
  ui.helperName.disabled = true;
  ui.modelState.textContent = "Connecting…";
  update();
  try {
    const names = await models(address, key);
    if (!names.length) throw Error("it offers no model");
    for (const name of names) line(ui.modelName, "option", name).value = name;
    ui.modelName.value = names.includes(wanted) ? wanted : names[0];
    ui.modelName.disabled = false;
    model = {address, key, name: ui.modelName.value};
    await chrome.storage.local.set({model, helper: {address: helperAddress, key: helperKey, name: wantedHelper}});
    ui.modelState.textContent = "Connected.";
  } catch (error) {
    ui.modelState.textContent = `No model answered at ${address}: ${error.message}`;
    update();
    return;
  }
  if (helperAddress) {
    try {
      const names = await models(helperAddress, helperKey);
      if (!names.length) throw Error("it offers no model");
      for (const name of names) line(ui.helperName, "option", name).value = name;
      ui.helperName.value = names.includes(wantedHelper) ? wantedHelper : names[0];
      ui.helperName.disabled = false;
      helper = {address: helperAddress, key: helperKey, name: ui.helperName.value};
      await chrome.storage.local.set({helper});
      ui.modelState.textContent = `Connected. ${helper.name} is asked when unsure.`;
    } catch (error) {
      ui.modelState.textContent = `Connected, but no stronger model answered at ${helperAddress}: ${error.message}`;
    }
  }
  update();
}

ui.modelForm.onsubmit = event => {
  event.preventDefault();
  connect(ui.modelAddress.value.trim().replace(/\/+$/, ""), ui.modelKey.value, undefined,
    ui.helperAddress.value.trim().replace(/\/+$/, ""), ui.helperKey.value);
};
ui.helperName.onchange = () => {
  helper = {...helper, name: ui.helperName.value};
  chrome.storage.local.set({helper});
  ui.modelState.textContent = `Connected. ${helper.name} is asked when unsure.`;
};
ui.modelName.onchange = () => {
  model = {...model, name: ui.modelName.value};
  chrome.storage.local.set({model});
};

function show(kind, data) {
  if (kind === "step" || kind === "note") line(ui.steps, "li", data.text);
  if (kind === "error") line(ui.steps, "li", data.text);
  if (kind === "say") line(ui.steps, "li", data.text);
  if (kind === "ask") {
    asked = data.id;
    ui.question.textContent = data.text;
    ui.answer.value = "";
  }
  if (kind === "finished" || kind === "broken") {
    session = asked = null;
    ui.agentState.textContent = "";
    ui.outcome.replaceChildren();
    const said = {done: "", needs_person: "Peach needs you: ", blocked: "The site refused: ", stopped: "Stopped. ",
      failed: "Peach could not do it: "}[data.outcome] ?? "Peach broke off: ";
    line(ui.outcome, "p", said + data.text);
    // The words the answer rests on, as they stand on the page, so the person can judge it.
    for (const quote of data.quotes ?? []) {
      const where = line(ui.outcome, "blockquote", quote.text);
      const link = line(line(where, "footer", "On "), "a", quote.page || quote.url);
      link.href = quote.url;
      link.target = "_blank";
      link.rel = "noreferrer";
    }
    for (const address of data.addresses ?? []) {
      const link = line(line(ui.outcome, "p", "Read on "), "a", address);
      link.href = address;
      link.target = "_blank";
      link.rel = "noreferrer";
    }
  }
  update();
}

ui.taskForm.onsubmit = async event => {
  event.preventDefault();
  if (session || !model) return;
  ui.steps.replaceChildren();
  ui.outcome.replaceChildren();
  ui.begin.disabled = true;
  const allowed = await chrome.extension.isAllowedIncognitoAccess();
  update();
  if (session) return;
  if (!allowed) {
    line(ui.outcome, "p", "Peach works in a private window, so that its pages start signed out. " +
      "Open chrome://extensions, choose Details for Peach Companion, and switch on “Allow in Incognito”.");
    return;
  }
  session = new Session({model, helper, show});
  ui.agentState.textContent = "Working…";
  update();
  session.start(ui.task.value.trim());
};
ui.halt.onclick = () => session?.stop();

function answer(kind) {
  if (!session || !asked) return;
  const to = asked;
  asked = null;
  line(ui.steps, "li", `${ui.question.textContent} — ${kind === "text" ? ui.answer.value : kind}`);
  update();
  session.reply(to, kind, ui.answer.value);
}
ui.answerForm.onsubmit = event => {
  event.preventDefault();
  if (ui.answer.value.trim()) answer("text");
};
ui.answerYes.onclick = () => answer("yes");
ui.answerNo.onclick = () => answer("no");

// Closing the panel ends the task, because the host lives in this page.
addEventListener("pagehide", () => session?.stop());

const {model: saved, helper: savedHelper} = await chrome.storage.local.get(["model", "helper"]);
if (saved?.address) {
  ui.modelAddress.value = saved.address;
  ui.modelKey.value = saved.key ?? "";
  ui.helperAddress.value = savedHelper?.address ?? "";
  ui.helperKey.value = savedHelper?.key ?? "";
  connect(saved.address, saved.key ?? "", saved.name, savedHelper?.address ?? "", savedHelper?.key ?? "", savedHelper?.name);
}
update();

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

class FakeElement {
  constructor(tagName) {
    this.tagName = tagName.toUpperCase();
    this.attributes = new Map();
    this.children = [];
    this.dataset = {};
    this.hidden = false;
    this.disabled = false;
    this.readOnly = false;
    this.id = "";
    this.textContent = "";
  }

  addEventListener(type, listener) {
    this[`on${type}`] = listener;
  }

  append(...children) {
    this.children.push(...children);
  }

  closest() {
    return null;
  }

  getAttribute(name) {
    return this.attributes.get(name) || null;
  }

  hasAttribute(name) {
    return this.attributes.has(name);
  }

  matches(selector) {
    return selector.split(",").some((candidate) => candidate.trim().toUpperCase() === this.tagName);
  }

  querySelector(selector) {
    return this.children.flatMap(descendants).find((element) => element.matches(selector)) || null;
  }

  setAttribute(name, value) {
    this.attributes.set(name, String(value));
  }
}

class FakeInputElement extends FakeElement {
  constructor() {
    super("input");
    this.type = "text";
    this.value = "";
  }
}

class FakeSelectElement extends FakeElement {}
class FakeTextAreaElement extends FakeElement {}

function descendants(root) {
  return [root, ...root.children.flatMap(descendants)];
}

function createHarness(url, initialControls = []) {
  const controls = [...initialControls];
  const documentElement = new FakeElement("html");
  const document = {
    body: { innerText: "" },
    documentElement,
    title: "Delayed application",
    createElement: (tagName) => new FakeElement(tagName),
    getElementById: (id) => descendants(documentElement).find((element) => element.id === id) || null,
    querySelectorAll: () => controls
  };
  let observer;
  class FakeMutationObserver {
    constructor(callback) {
      this.callback = callback;
      observer = this;
    }

    observe() {}
  }

  const context = vm.createContext({
    CSS: { escape: (value) => value },
    Element: FakeElement,
    HTMLInputElement: FakeInputElement,
    HTMLSelectElement: FakeSelectElement,
    HTMLTextAreaElement: FakeTextAreaElement,
    JobLensAgentCore: {},
    MutationObserver: FakeMutationObserver,
    URL,
    addEventListener: () => {},
    document,
    location: { href: url },
    setTimeout
  });
  const source = fs.readFileSync(
    path.resolve(__dirname, "..", "content-script.js"),
    "utf8"
  );

  vm.runInContext(source, context);
  return { controls, document, documentElement, observer };
}

async function notifyFieldChange(observer, addedNodes, removedNodes = []) {
  observer.callback([{ type: "childList", addedNodes, removedNodes }]);
  await new Promise((resolve) => setTimeout(resolve, 150));
}

test("mounts one Finish Form control when an application SPA adds fields later", async () => {
  const { controls, document, documentElement, observer } = createHarness(
    "https://example.test/apply"
  );
  assert.equal(document.getElementById("joblens-finish-form"), null);

  const input = new FakeInputElement();
  controls.push(input);
  await notifyFieldChange(observer, [input]);

  const container = document.getElementById("joblens-finish-form");
  assert.ok(container);
  assert.equal(container.hidden, false);
  assert.equal(
    descendants(documentElement).filter((element) => element.id === "joblens-finish-form").length,
    1
  );

  controls.length = 0;
  await notifyFieldChange(observer, [], [input]);
  assert.equal(container.hidden, true);

  const textarea = new FakeTextAreaElement("textarea");
  controls.push(textarea);
  await notifyFieldChange(observer, [textarea]);
  assert.equal(container.hidden, false);
});

test("does not mount on an ordinary page that merely contains an editable control", async () => {
  const search = new FakeInputElement();
  search.setAttribute("aria-label", "Search");
  const { document, observer } = createHarness("https://www.netflix.com/browse", [search]);

  assert.equal(document.getElementById("joblens-finish-form"), null);
  assert.equal(observer, undefined);
});

test("mounts outside an application route when the form has resume and contact evidence", async () => {
  const controls = [];
  for (const label of ["Resume", "First name", "Email"]) {
    const input = new FakeInputElement();
    input.setAttribute("aria-label", label);
    controls.push(input);
  }
  const { document } = createHarness("https://jobs.lever.co/example/123", controls);

  const container = document.getElementById("joblens-finish-form");
  assert.ok(container);
  assert.equal(container.hidden, false);
});

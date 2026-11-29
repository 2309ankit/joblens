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

test("mounts one Finish Form control when an SPA adds editable fields later", async () => {
  const controls = [];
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
    addEventListener: () => {},
    document,
    location: { href: "https://example.test/apply" },
    setTimeout
  });
  const source = fs.readFileSync(
    path.resolve(__dirname, "..", "content-script.js"),
    "utf8"
  );

  vm.runInContext(source, context);
  assert.equal(document.getElementById("joblens-finish-form"), null);

  const input = new FakeInputElement();
  controls.push(input);
  observer.callback([{ type: "childList", addedNodes: [input], removedNodes: [] }]);
  observer.callback([{ type: "childList", addedNodes: [input], removedNodes: [] }]);
  await new Promise((resolve) => setTimeout(resolve, 150));

  const container = document.getElementById("joblens-finish-form");
  assert.ok(container);
  assert.equal(container.hidden, false);
  assert.equal(
    descendants(documentElement).filter((element) => element.id === "joblens-finish-form").length,
    1
  );

  controls.length = 0;
  observer.callback([{ type: "childList", addedNodes: [], removedNodes: [input] }]);
  await new Promise((resolve) => setTimeout(resolve, 150));
  assert.equal(container.hidden, true);

  const textarea = new FakeTextAreaElement("textarea");
  controls.push(textarea);
  observer.callback([{ type: "childList", addedNodes: [textarea], removedNodes: [] }]);
  await new Promise((resolve) => setTimeout(resolve, 150));
  assert.equal(container.hidden, false);
});

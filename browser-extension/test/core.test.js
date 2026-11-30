const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const core = require("../core.js");

test("development extension defaults to the reviewed production backend", () => {
  const extensionRoot = path.resolve(__dirname, "..");
  const background = fs.readFileSync(path.join(extensionRoot, "background.js"), "utf8");
  const contentScript = fs.readFileSync(path.join(extensionRoot, "content-script.js"), "utf8");
  const options = fs.readFileSync(path.join(extensionRoot, "options.js"), "utf8");
  const manifest = JSON.parse(fs.readFileSync(path.join(extensionRoot, "manifest.json"), "utf8"));
  const packageMetadata = JSON.parse(
    fs.readFileSync(path.join(extensionRoot, "package.json"), "utf8")
  );

  assert.match(background, /DEFAULT_BACKEND = "https:\/\/joblens-demo\.onrender\.com"/);
  assert.match(options, /backendUrl: "https:\/\/joblens-demo\.onrender\.com"/);
  assert.equal(manifest.version, "0.1.4");
  assert.equal(packageMetadata.version, manifest.version);
  assert.ok(manifest.host_permissions.includes("https://joblens-demo.onrender.com/*"));
  assert.doesNotMatch(background, /COVER_LETTER/);
  assert.doesNotMatch(contentScript, /Create Cover Letter|cover-letter/);
});

test("content scripts are limited to supported hiring systems", () => {
  const extensionRoot = path.resolve(__dirname, "..");
  const manifest = JSON.parse(fs.readFileSync(path.join(extensionRoot, "manifest.json"), "utf8"));
  const matches = manifest.content_scripts.flatMap((script) => script.matches || []);

  assert.ok(matches.includes("https://apply.workable.com/*"));
  assert.ok(matches.includes("https://jobs.apple.com/*"));
  assert.equal(matches.includes("http://*/*"), false);
  assert.equal(matches.includes("https://*/*"), false);
  assert.equal(matches.some((match) => match.includes("netflix.com")), false);
});

test("buildSnapshot bounds fields, labels, options, and job text", () => {
  const snapshot = core.buildSnapshot(
    { url: "https://example.test/apply", title: "Apply", jobText: "x".repeat(500) },
    [
      { id: "email", label: "Email", type: "email", required: true, options: [] },
      { id: "password", label: "Password", type: "password", options: [] },
      { id: "email", label: "Duplicate", type: "email", options: [] },
      { id: "country", label: "Country", type: "select", options: ["Singapore", "India"] }
    ],
    { maxFields: 2, maxJobTextCharacters: 100 }
  );

  assert.equal(snapshot.jobText.length, 100);
  assert.deepEqual(
    snapshot.fields.map((field) => field.id),
    ["email", "country"]
  );
});

test("executableActions rejects unknown, user-review, and oversized actions", () => {
  const actions = core.executableActions(
    {
      actions: [
        { type: "SET_TEXT", fieldId: "email", value: "person@example.test" },
        { type: "REQUEST_USER", fieldId: "visa", value: "" },
        { type: "SET_TEXT", fieldId: "unknown", value: "value" },
        { type: "SET_TEXT", fieldId: "email", value: "x".repeat(1001) },
        { type: "COMPLETE", fieldId: "", value: "" }
      ]
    },
    ["email", "visa"]
  );

  assert.deepEqual(actions, [
    { type: "SET_TEXT", fieldId: "email", value: "person@example.test" }
  ]);
});

test("reports user-review actions and token usage", () => {
  const plan = {
    actions: [{ type: "REQUEST_USER", fieldId: "salary", value: "" }],
    inputTokens: 420,
    outputTokens: 90
  };
  assert.equal(core.reviewActions(plan).length, 1);
  assert.equal(core.tokenSummary(plan), "420 in / 90 out");
});

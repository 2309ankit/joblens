const test = require("node:test");
const assert = require("node:assert/strict");
const core = require("../core.js");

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

test("detects cover-letter cues without matching unrelated cover text", () => {
  assert.equal(core.hasCoverLetterCue(["Upload your cover letter"]), true);
  assert.equal(core.hasCoverLetterCue(["Motivation letter (optional)"]), true);
  assert.equal(core.hasCoverLetterCue(["Cover image", "Letter of recommendation"]), false);
});

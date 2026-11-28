(function initialiseJobLensAgentCore(root, factory) {
  const api = factory();
  if (typeof module === "object" && module.exports) {
    module.exports = api;
  }
  root.JobLensAgentCore = api;
})(typeof globalThis === "object" ? globalThis : this, function createCore() {
  "use strict";

  const ALLOWED_FIELD_TYPES = new Set([
    "text",
    "email",
    "tel",
    "url",
    "number",
    "date",
    "month",
    "textarea",
    "select",
    "checkbox",
    "radio"
  ]);
  const EXECUTABLE_ACTIONS = new Set(["SET_TEXT", "SELECT", "CHECK"]);

  function bounded(value, maximum) {
    const normalized = typeof value === "string" ? value.trim() : "";
    return normalized.length <= maximum ? normalized : normalized.slice(0, maximum);
  }

  function normalizeField(field) {
    const type = bounded(field?.type, 40).toLowerCase();
    if (!bounded(field?.id, 200) || !ALLOWED_FIELD_TYPES.has(type)) {
      return null;
    }
    const options = Array.isArray(field.options)
      ? field.options
          .map((option) => bounded(option, 200))
          .filter(Boolean)
          .slice(0, 40)
      : [];
    return {
      id: bounded(field.id, 200),
      label: bounded(field.label, 300),
      type,
      required: Boolean(field.required),
      hasValue: Boolean(field.hasValue),
      options
    };
  }

  function buildSnapshot(page, fields, limits = {}) {
    const maxFields = Math.min(Math.max(limits.maxFields || 80, 1), 200);
    const maxJobTextCharacters = Math.min(
      Math.max(limits.maxJobTextCharacters || 12000, 100),
      30000
    );
    const seen = new Set();
    const normalizedFields = [];
    for (const candidate of fields || []) {
      const field = normalizeField(candidate);
      if (!field || seen.has(field.id)) continue;
      seen.add(field.id);
      normalizedFields.push(field);
      if (normalizedFields.length >= maxFields) break;
    }
    return {
      pageUrl: bounded(page?.url, 2000),
      pageTitle: bounded(page?.title, 300),
      jobText: bounded(page?.jobText, maxJobTextCharacters),
      fields: normalizedFields
    };
  }

  function executableActions(plan, knownFieldIds) {
    const known = new Set(knownFieldIds || []);
    if (!plan || !Array.isArray(plan.actions)) return [];
    return plan.actions.filter(
      (action) =>
        action &&
        EXECUTABLE_ACTIONS.has(action.type) &&
        typeof action.fieldId === "string" &&
        known.has(action.fieldId) &&
        typeof action.value === "string" &&
        action.value.length <= 1000
    );
  }

  function reviewActions(plan) {
    if (!plan || !Array.isArray(plan.actions)) return [];
    return plan.actions.filter((action) => action?.type === "REQUEST_USER");
  }

  function tokenSummary(plan) {
    const input = Number.isInteger(plan?.inputTokens) ? plan.inputTokens : null;
    const output = Number.isInteger(plan?.outputTokens) ? plan.outputTokens : null;
    return input === null && output === null ? "Tokens unavailable" : `${input ?? "?"} in / ${output ?? "?"} out`;
  }

  function hasCoverLetterCue(values) {
    return (values || []).some((value) =>
      /\b(cover|motivation|motivational)\s+letter\b/i.test(bounded(value, 2000))
    );
  }

  return { buildSnapshot, executableActions, reviewActions, tokenSummary, hasCoverLetterCue };
});

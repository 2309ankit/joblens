(function runJobLensApplicationAgent() {
  "use strict";

  const core = globalThis.JobLensAgentCore;
  const CONTAINER_ID = "joblens-finish-form";
  const CONTROL_ID = "joblens-finish-form-control";
  const PANEL_ID = "joblens-finish-form-panel";
  const FIELD_ID_ATTRIBUTE = "data-joblens-agent-field";
  const OBSERVER_MARKER = "data-joblens-finish-form-observer";
  const RESCAN_DELAY_MILLISECONDS = 100;
  const FIELD_SELECTOR = "input, select, textarea";
  const APPLICATION_ROUTE_PATTERN = /(?:^|[/_.-])(apply|application)(?:[/_.-]|$)/i;
  const APPLICATION_HOST_PATTERN =
    /(^|\.)(apply\.workable\.com|jobs\.apple\.com|boards\.greenhouse\.io|job-boards\.greenhouse\.io|jobs\.lever\.co|jobs\.ashbyhq\.com|jobs\.smartrecruiters\.com|careers\.smartrecruiters\.com|myworkdayjobs\.com)$/i;
  const RESUME_LABEL_PATTERN = /\b(resume|résumé|cv|curriculum vitae)\b/i;
  const CONTACT_LABEL_PATTERNS = [
    /\bfirst name\b/i,
    /\blast name\b/i,
    /\bfull name\b/i,
    /\be-?mail\b/i,
    /\b(phone|mobile)\b/i
  ];
  const SUPPORTED_INPUT_TYPES = new Set([
    "text",
    "email",
    "tel",
    "url",
    "number",
    "date",
    "month",
    "checkbox",
    "radio"
  ]);

  if (!shouldObservePage()) return;
  if (document.documentElement.hasAttribute(OBSERVER_MARKER)) return;
  document.documentElement.setAttribute(OBSERVER_MARKER, "true");

  let rescanTimer = null;
  synchronizeControl();

  const observer = new MutationObserver(scheduleSynchronizeControl);
  observer.observe(document.documentElement, {
    childList: true,
    subtree: true,
    attributes: true,
    attributeFilter: ["aria-hidden", "disabled", "readonly", "type"]
  });
  globalThis.addEventListener("pageshow", scheduleSynchronizeControl);
  globalThis.addEventListener("popstate", scheduleSynchronizeControl);

  function scheduleSynchronizeControl(mutations) {
    if (
      Array.isArray(mutations) &&
      mutations.length &&
      !mutations.some(mutationMayAffectControls)
    ) {
      return;
    }
    if (rescanTimer !== null) return;
    rescanTimer = setTimeout(() => {
      rescanTimer = null;
      synchronizeControl();
    }, RESCAN_DELAY_MILLISECONDS);
  }

  function mutationMayAffectControls(mutation) {
    if (mutation.type === "attributes") return containsField(mutation.target);
    return [...(mutation.addedNodes || []), ...(mutation.removedNodes || [])].some(containsField);
  }

  function containsField(node) {
    return (
      node instanceof Element &&
      (node.matches(FIELD_SELECTOR) || Boolean(node.querySelector(FIELD_SELECTOR)))
    );
  }

  function synchronizeControl() {
    const controls = editableControls();
    let container = document.getElementById(CONTAINER_ID);
    if (!controls.length || !isLikelyApplicationPage()) {
      if (container) container.hidden = true;
      return;
    }
    if (!container) container = mountControl();
    container.hidden = false;
  }

  function mountControl() {
    const button = document.createElement("button");
    button.id = CONTROL_ID;
    button.type = "button";
    button.textContent = "Finish Form";
    button.setAttribute("aria-describedby", PANEL_ID);
    button.addEventListener("click", () => {
      const currentControls = editableControls();
      if (!currentControls.length || !isLikelyApplicationPage()) {
        synchronizeControl();
        return;
      }
      const indexed = indexControls(currentControls);
      void finishForm(button, indexed);
    });

    const panel = document.createElement("div");
    panel.id = PANEL_ID;
    panel.setAttribute("role", "status");
    panel.setAttribute("aria-live", "polite");
    panel.textContent = "Ready for one safe, non-submitting pass.";

    const container = document.createElement("aside");
    container.id = CONTAINER_ID;
    container.setAttribute("aria-label", "JobLens application agent");
    container.append(button, panel);
    document.documentElement.append(container);
    return container;
  }

  function isLikelyApplicationPage() {
    return hasApplicationRoute() || hasApplicationFormEvidence();
  }

  function shouldObservePage() {
    const pageUrl = currentPageUrl();
    return (
      hasApplicationRoute(pageUrl) ||
      (pageUrl !== null && APPLICATION_HOST_PATTERN.test(pageUrl.hostname)) ||
      hasApplicationFormEvidence()
    );
  }

  function currentPageUrl() {
    try {
      return new URL(location.href);
    } catch {
      return null;
    }
  }

  function hasApplicationRoute(pageUrl = currentPageUrl()) {
    return Boolean(
      pageUrl &&
        (APPLICATION_ROUTE_PATTERN.test(pageUrl.pathname) ||
          APPLICATION_ROUTE_PATTERN.test(pageUrl.search))
    );
  }

  function hasApplicationFormEvidence() {
    const labels = [...document.querySelectorAll(FIELD_SELECTOR)].map(labelFor).join(" ");
    if (!RESUME_LABEL_PATTERN.test(labels)) return false;
    return CONTACT_LABEL_PATTERNS.filter((pattern) => pattern.test(labels)).length >= 2;
  }

  async function finishForm(trigger, indexedControls) {
    trigger.disabled = true;
    setPanel("Working… JobLens is inspecting the current form.", "working");
    const descriptors = indexedControls.map(({ id, element }) => describeControl(id, element));
    const snapshot = core.buildSnapshot(
      {
        url: location.href,
        title: document.title,
        jobText: document.body?.innerText || ""
      },
      descriptors
    );
    try {
      const response = await chrome.runtime.sendMessage({
        type: "JOBLENS_PLAN_FORM",
        snapshot
      });
      if (!response?.ok) throw new Error(response?.error || "The agent returned no plan");
      const plan = response.plan;
      const executable = core.executableActions(
        plan,
        indexedControls.map(({ id }) => id)
      );
      const results = executable.map((action) => executeAction(action, indexedControls));
      const applied = results.filter(Boolean).length;
      const review = core.reviewActions(plan);
      renderResult(plan, applied, review);
    } catch (error) {
      const message = error instanceof Error ? error.message : "The application agent failed";
      setPanel(`Stopped safely: ${message.slice(0, 300)}`, "error");
    } finally {
      trigger.disabled = false;
    }
  }

  function editableControls() {
    return [...document.querySelectorAll(FIELD_SELECTOR)].filter((element) => {
      if (element.disabled || element.readOnly || element.closest("[aria-hidden='true']")) return false;
      if (element instanceof HTMLInputElement) {
        return SUPPORTED_INPUT_TYPES.has((element.type || "text").toLowerCase());
      }
      return element instanceof HTMLSelectElement || element instanceof HTMLTextAreaElement;
    });
  }

  function indexControls(elements) {
    return elements.slice(0, 80).map((element, index) => {
      const id = `field-${index + 1}`;
      element.setAttribute(FIELD_ID_ATTRIBUTE, id);
      return { id, element };
    });
  }

  function describeControl(id, element) {
    const type = controlType(element);
    const options =
      element instanceof HTMLSelectElement
        ? [...element.options].map((option) => option.textContent?.trim() || option.value).filter(Boolean)
        : element instanceof HTMLInputElement && element.type === "radio"
          ? [element.value || labelFor(element)]
          : [];
    return {
      id,
      label: labelFor(element),
      type,
      required: element.required || element.getAttribute("aria-required") === "true",
      hasValue: hasValue(element),
      options
    };
  }

  function controlType(element) {
    if (element instanceof HTMLTextAreaElement) return "textarea";
    if (element instanceof HTMLSelectElement) return "select";
    return (element.type || "text").toLowerCase();
  }

  function labelFor(element) {
    const aria = element.getAttribute("aria-label");
    if (aria) return aria.trim();
    const labelledBy = element.getAttribute("aria-labelledby");
    if (labelledBy) {
      const text = labelledBy
        .split(/\s+/)
        .map((id) => document.getElementById(id)?.textContent || "")
        .join(" ")
        .trim();
      if (text) return text;
    }
    if (element.id) {
      const explicit = document.querySelector(`label[for="${CSS.escape(element.id)}"]`);
      if (explicit?.textContent?.trim()) return explicit.textContent.trim();
    }
    const wrapping = element.closest("label");
    if (wrapping?.textContent?.trim()) return wrapping.textContent.trim();
    return element.getAttribute("placeholder") || element.getAttribute("name") || "Unlabelled field";
  }

  function hasValue(element) {
    if (element instanceof HTMLInputElement && ["checkbox", "radio"].includes(element.type)) {
      return element.checked;
    }
    return Boolean(element.value?.trim());
  }

  function executeAction(action, indexedControls) {
    const target = indexedControls.find(({ id }) => id === action.fieldId)?.element;
    if (!target || target.disabled || target.readOnly) return false;
    if (action.type === "SET_TEXT" && (target instanceof HTMLInputElement || target instanceof HTMLTextAreaElement)) {
      if (target instanceof HTMLInputElement && !SUPPORTED_INPUT_TYPES.has(target.type)) return false;
      target.focus();
      target.value = action.value;
      notify(target);
      return true;
    }
    if (action.type === "SELECT" && target instanceof HTMLSelectElement) {
      const option = [...target.options].find(
        (candidate) => (candidate.textContent?.trim() || candidate.value) === action.value
      );
      if (!option) return false;
      target.value = option.value;
      notify(target);
      return true;
    }
    if (action.type === "SELECT" && target instanceof HTMLInputElement && target.type === "radio") {
      if ((target.value || labelFor(target)) !== action.value) return false;
      target.checked = true;
      notify(target);
      return true;
    }
    if (action.type === "CHECK" && target instanceof HTMLInputElement && target.type === "checkbox") {
      target.checked = action.value === "true";
      notify(target);
      return true;
    }
    return false;
  }

  function notify(element) {
    element.dispatchEvent(new Event("input", { bubbles: true }));
    element.dispatchEvent(new Event("change", { bubbles: true }));
  }

  function renderResult(plan, applied, review) {
    const tokenText = core.tokenSummary(plan);
    if (review.length) {
      const items = review
        .slice(0, 8)
        .map((action) => `• ${action.reason}`)
        .join("\n");
      setPanel(`${applied} fields filled. Review needed:\n${items}\n${tokenText}`, "review");
      return;
    }
    setPanel(`${applied} fields filled. No submission was made. ${tokenText}`, "complete");
  }

  function setPanel(message, state) {
    const panel = document.getElementById(PANEL_ID);
    panel.dataset.state = state;
    panel.textContent = message;
  }
})();

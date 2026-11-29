(function runJobLensApplicationAgent() {
  "use strict";

  const core = globalThis.JobLensAgentCore;
  const CONTROL_ID = "joblens-finish-form-control";
  const PANEL_ID = "joblens-finish-form-panel";
  const FIELD_ID_ATTRIBUTE = "data-joblens-agent-field";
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

  const controls = editableControls();
  const coverLetterAvailable = hasCoverLetterCue();
  if ((!controls.length && !coverLetterAvailable) || document.getElementById(CONTROL_ID)) return;
  const indexed = indexControls(controls);
  const button = document.createElement("button");
  button.id = CONTROL_ID;
  button.type = "button";
  button.textContent = "Finish Form";
  button.hidden = !controls.length;
  button.setAttribute("aria-describedby", PANEL_ID);
  button.addEventListener("click", () => finishForm(button, indexed));

  const coverLetterButton = document.createElement("button");
  coverLetterButton.id = "joblens-create-cover-letter";
  coverLetterButton.type = "button";
  coverLetterButton.textContent = "Create Cover Letter";
  coverLetterButton.hidden = !coverLetterAvailable;
  coverLetterButton.addEventListener("click", () => createCoverLetter(coverLetterButton));

  const panel = document.createElement("div");
  panel.id = PANEL_ID;
  panel.setAttribute("role", "status");
  panel.setAttribute("aria-live", "polite");
  panel.textContent = "Ready for one safe, non-submitting pass.";

  const container = document.createElement("aside");
  container.id = "joblens-finish-form";
  container.setAttribute("aria-label", "JobLens application agent");
  container.append(button, coverLetterButton, panel);
  document.documentElement.append(container);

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

  async function createCoverLetter(trigger) {
    trigger.disabled = true;
    setPanel("Working… JobLens is preparing an evidence-backed draft.", "working");
    const snapshot = core.buildSnapshot(
      {
        url: location.href,
        title: document.title,
        jobText: document.body?.innerText || ""
      },
      []
    );
    try {
      const response = await chrome.runtime.sendMessage({
        type: "JOBLENS_CREATE_COVER_LETTER",
        snapshot
      });
      if (!response?.ok) {
        throw new Error(response?.error || "The cover-letter tool returned no draft");
      }
      renderCoverLetter(response.plan);
    } catch (error) {
      const message = error instanceof Error ? error.message : "Cover-letter generation failed";
      setPanel(`Stopped safely: ${message.slice(0, 300)}`, "error");
    } finally {
      trigger.disabled = false;
    }
  }

  function hasCoverLetterCue() {
    const fileLabels = [...document.querySelectorAll("input[type='file']")].map(labelFor);
    return core.hasCoverLetterCue([
      document.title,
      ...fileLabels,
      (document.body?.innerText || "").slice(0, 12000)
    ]);
  }

  function renderCoverLetter(draft) {
    const panel = document.getElementById(PANEL_ID);
    panel.dataset.state = "review";
    panel.textContent = "";
    const heading = document.createElement("strong");
    heading.textContent = `${draft.cached ? "Cached" : "New"} draft: ${draft.subject}`;
    const preview = document.createElement("div");
    preview.className = "joblens-cover-letter-preview";
    preview.textContent = [
      draft.salutation,
      ...(draft.paragraphs || []).map((paragraph) => paragraph.text),
      draft.closing
    ].join("\n\n");
    const download = document.createElement("button");
    download.type = "button";
    download.textContent = "Download verified PDF";
    download.addEventListener("click", () => downloadCoverLetter(download, draft));
    const note = document.createElement("span");
    note.textContent = `Review before attaching. ${core.tokenSummary(draft)}`;
    panel.append(heading, preview, download, note);
  }

  async function downloadCoverLetter(trigger, draft) {
    trigger.disabled = true;
    try {
      const response = await chrome.runtime.sendMessage({
        type: "JOBLENS_DOWNLOAD_COVER_LETTER",
        downloadUrl: draft.downloadUrl
      });
      if (!response?.ok) {
        throw new Error(response?.error || "The PDF could not be downloaded");
      }
      const binary = atob(response.plan.base64);
      const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0));
      const url = URL.createObjectURL(
        new Blob([bytes], { type: response.plan.contentType })
      );
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = draft.filename;
      anchor.click();
      URL.revokeObjectURL(url);
      trigger.textContent = "PDF downloaded";
    } catch (error) {
      const message = error instanceof Error ? error.message : "The PDF could not be downloaded";
      setPanel(`Stopped safely: ${message.slice(0, 300)}`, "error");
    } finally {
      trigger.disabled = false;
    }
  }

  function editableControls() {
    return [...document.querySelectorAll("input, select, textarea")].filter((element) => {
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

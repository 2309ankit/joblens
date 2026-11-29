const DEFAULT_BACKEND = "https://joblens-demo.onrender.com";

chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
  const operation =
    message?.type === "JOBLENS_PLAN_FORM"
      ? planForm(message.snapshot)
      : null;
  if (!operation) return false;
  operation
    .then((plan) => sendResponse({ ok: true, plan }))
    .catch((error) => sendResponse({ ok: false, error: safeMessage(error) }));
  return true;
});

async function planForm(snapshot) {
  const stored = await chrome.storage.local.get({ backendUrl: DEFAULT_BACKEND });
  const backendUrl = normalizeBackendUrl(stored.backendUrl);
  const response = await fetch(`${backendUrl}/api/application-agent/plan`, {
    method: "POST",
    credentials: "include",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(snapshot)
  });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(body.message || `JobLens returned HTTP ${response.status}`);
  }
  return body;
}

function normalizeBackendUrl(value) {
  const parsed = new URL(typeof value === "string" ? value : DEFAULT_BACKEND);
  if (!["http:", "https:"].includes(parsed.protocol)) {
    throw new Error("The JobLens backend URL must use HTTP or HTTPS");
  }
  const trustedLocal =
    parsed.protocol === "http:" && ["localhost", "127.0.0.1"].includes(parsed.hostname);
  const trustedDemo =
    parsed.protocol === "https:" && parsed.hostname === "joblens-demo.onrender.com";
  if (!trustedLocal && !trustedDemo) {
    throw new Error("Use a local JobLens backend or the reviewed JobLens demo host");
  }
  return parsed.origin;
}

function safeMessage(error) {
  return error instanceof Error && error.message
    ? error.message.slice(0, 300)
    : "The JobLens application agent is unavailable";
}

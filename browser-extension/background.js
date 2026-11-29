const DEFAULT_BACKEND = "https://joblens-demo.onrender.com";

chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
  const operation =
    message?.type === "JOBLENS_PLAN_FORM"
      ? planForm(message.snapshot)
      : message?.type === "JOBLENS_CREATE_COVER_LETTER"
        ? createCoverLetter(message.snapshot)
        : message?.type === "JOBLENS_DOWNLOAD_COVER_LETTER"
          ? downloadCoverLetter(message.downloadUrl)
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

async function createCoverLetter(snapshot) {
  return requestJson("/api/application-agent/cover-letters", {
    pageUrl: snapshot.pageUrl,
    pageTitle: snapshot.pageTitle,
    jobText: snapshot.jobText
  });
}

async function requestJson(path, body) {
  const stored = await chrome.storage.local.get({ backendUrl: DEFAULT_BACKEND });
  const backendUrl = normalizeBackendUrl(stored.backendUrl);
  const response = await fetch(`${backendUrl}${path}`, {
    method: "POST",
    credentials: "include",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body)
  });
  const responseBody = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(responseBody.message || `JobLens returned HTTP ${response.status}`);
  }
  return responseBody;
}

async function downloadCoverLetter(downloadUrl) {
  if (
    typeof downloadUrl !== "string" ||
    !/^\/api\/application-agent\/cover-letters\/[0-9a-f-]+\/pdf$/.test(downloadUrl)
  ) {
    throw new Error("JobLens returned an invalid cover-letter download URL");
  }
  const stored = await chrome.storage.local.get({ backendUrl: DEFAULT_BACKEND });
  const backendUrl = normalizeBackendUrl(stored.backendUrl);
  const response = await fetch(`${backendUrl}${downloadUrl}`, {
    credentials: "include",
    headers: { Accept: "application/pdf" }
  });
  if (!response.ok) throw new Error(`JobLens returned HTTP ${response.status}`);
  const bytes = new Uint8Array(await response.arrayBuffer());
  let binary = "";
  for (let offset = 0; offset < bytes.length; offset += 8192) {
    binary += String.fromCharCode(...bytes.subarray(offset, offset + 8192));
  }
  return { base64: btoa(binary), contentType: "application/pdf" };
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

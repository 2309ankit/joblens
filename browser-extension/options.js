const input = document.getElementById("backend-url");
const status = document.getElementById("status");

chrome.storage.local.get({ backendUrl: "https://joblens-demo.onrender.com" }).then(({ backendUrl }) => {
  input.value = backendUrl;
});

document.getElementById("save").addEventListener("click", async () => {
  try {
    const url = new URL(input.value);
    if (!["http:", "https:"].includes(url.protocol)) throw new Error();
    const trustedLocal =
      url.protocol === "http:" && ["localhost", "127.0.0.1"].includes(url.hostname);
    const trustedDemo =
      url.protocol === "https:" && url.hostname === "joblens-demo.onrender.com";
    if (!trustedLocal && !trustedDemo) throw new Error();
    await chrome.storage.local.set({ backendUrl: url.origin });
    status.textContent = "Saved.";
  } catch {
    status.textContent = "Use local JobLens or the reviewed JobLens demo URL.";
  }
});

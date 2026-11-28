const input = document.getElementById("backend-url");
const status = document.getElementById("status");

chrome.storage.local.get({ backendUrl: "http://localhost:8080" }).then(({ backendUrl }) => {
  input.value = backendUrl;
});

document.getElementById("save").addEventListener("click", async () => {
  try {
    const url = new URL(input.value);
    if (!["http:", "https:"].includes(url.protocol)) throw new Error();
    await chrome.storage.local.set({ backendUrl: url.origin });
    status.textContent = "Saved.";
  } catch {
    status.textContent = "Enter a valid HTTP or HTTPS URL.";
  }
});

// Cover search on /books. Kept out of the template because the CSP blocks inline scripts.
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("image-book-search");
  if (!form) return;
  const status = document.getElementById("image-search-status");
  const results = document.getElementById("image-search-results");
  const button = form.querySelector("button[type=submit]");

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    status.textContent = "Reading cover text...";
    results.replaceChildren();
    button.disabled = true;
    try {
      const response = await fetch(form.dataset.apiUrl, {method: "POST", body: new FormData(form)});
      // A proxy answers without JSON when the app behind it crashed, restarted or timed out.
      const data = await response.json().catch(() => null);
      if (!response.ok || !data) {
        throw new Error(data?.message
          || `The server stopped before it could answer (HTTP ${response.status}). Please try again in a minute.`);
      }
      status.textContent = data.title_estimate
        ? `Detected title: ${data.title_estimate}`
        : "No title was detected on this cover.";
      for (const match of data.matches) {
        const item = document.createElement("li");
        item.className = "list-group-item d-flex justify-content-between align-items-center";
        const link = document.createElement("a");
        link.href = match.url;
        link.textContent = match.title;
        const score = document.createElement("span");
        score.className = "badge text-bg-secondary";
        score.textContent = `${match.score}% match`;
        item.append(link, score);
        results.append(item);
      }
      if (data.matches.length > 0 && !data.confident) {
        const warning = document.createElement("div");
        warning.className = "alert alert-warning mt-2 mb-0";
        warning.textContent = "Not sure about this one: the book may not be in our catalog. "
          + "Check the suggestions below, or try a straight, well-lit photo of the front cover.";
        status.append(warning);
      }
      if (data.title_estimate && data.matches.length === 0) {
        status.textContent += " No matching books are currently in the catalog.";
      }
    } catch (error) {
      status.textContent = error.message;
    } finally {
      button.disabled = false;
    }
  });
});

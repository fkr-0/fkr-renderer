import Fuse from "fuse.js";
import { q } from "./dom.mjs";

let cachedDocs = null;

async function loadSearchDocs(windowRef) {
  if (Array.isArray(cachedDocs)) return cachedDocs;

  if (Array.isArray(windowRef.__FKR_SEARCH_INDEX__)) {
    cachedDocs = windowRef.__FKR_SEARCH_INDEX__;
    return cachedDocs;
  }

  try {
    const response = await windowRef.fetch("/search-index.json");
    if (!response.ok) return [];
    const docs = await response.json();
    cachedDocs = Array.isArray(docs) ? docs : [];
    return cachedDocs;
  } catch (_err) {
    return [];
  }
}

function renderResults(documentRef, selector, results) {
  const container = q(documentRef, selector);
  if (!container) return;

  container.innerHTML = "";
  results.forEach((entry) => {
    const a = documentRef.createElement("a");
    a.href = entry.url;
    a.className = "site-search-result";
    a.textContent = entry.title || entry.url;
    container.appendChild(a);
  });
}

export function setupSearch({ documentRef, windowRef, selectors }) {
  const toggle = q(documentRef, selectors.searchToggle);
  const iconItems = q(documentRef, selectors.iconItems);
  const shell = q(documentRef, selectors.searchShell);
  const input = q(documentRef, selectors.searchInput);
  const close = q(documentRef, selectors.searchClose);

  if (!toggle || !iconItems || !shell || !input || !close) return;
  if (toggle.dataset.badgerSearchInitialized === "1") return;
  toggle.dataset.badgerSearchInitialized = "1";

  let fuse = null;
  let docsPromise = null;

  const open = async () => {
    iconItems.style.display = "none";
    shell.style.display = "flex";
    input.focus();

    if (!fuse) {
      docsPromise = docsPromise || loadSearchDocs(windowRef);
      const docs = await docsPromise;
      fuse = new Fuse(docs, {
        keys: ["title", "content", "url"],
        threshold: 0.35,
        includeScore: true,
      });
    }
  };

  const closeSearch = () => {
    shell.style.display = "none";
    iconItems.style.display = "flex";
    input.value = "";
    renderResults(documentRef, selectors.searchResults, []);
  };

  const onInput = async () => {
    const query = input.value.trim();
    if (!query) {
      renderResults(documentRef, selectors.searchResults, []);
      return;
    }

    if (!fuse) {
      docsPromise = docsPromise || loadSearchDocs(windowRef);
      const docs = await docsPromise;
      fuse = new Fuse(docs, {
        keys: ["title", "content", "url"],
        threshold: 0.35,
        includeScore: true,
      });
    }

    const results = fuse
      .search(query)
      .slice(0, 6)
      .map((result) => result.item);

    renderResults(documentRef, selectors.searchResults, results);
  };

  toggle.addEventListener("click", open);
  close.addEventListener("click", closeSearch);
  input.addEventListener("input", onInput);
}

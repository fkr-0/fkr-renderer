import { setupImageLightbox } from "./images.mjs";
import { refreshMermaidTheme, renderMermaidDiagrams } from "./mermaid.mjs";
import { initBadger } from "./runtime.mjs";

(function boot() {
  if (typeof window === "undefined" || typeof document === "undefined") {
    return;
  }

  const run = () => {
    initBadger(document, window);
    setupImageLightbox({ documentRef: document, windowRef: window });
    void renderMermaidDiagrams({ documentRef: document });
  };
  window.__FKR_BADGER_INIT__ = run;
  window.addEventListener("fkr:theme-changed", () => {
    void refreshMermaidTheme({ documentRef: document });
  });

  let refreshScheduled = false;
  const needsRefresh = () => {
    const imageNeedsRefresh = document.querySelector(
      '[data-image-lightbox]:not([data-badger-image-initialized="1"])',
    );
    const mermaidNeedsRefresh = document.querySelector('[data-mermaid-diagram="pending"]');
    const root = document.querySelector(".site-toolbar-shell");
    if (!root) return Boolean(imageNeedsRefresh || mermaidNeedsRefresh);
    const banner = root.querySelector(".bnr");
    const navbar = root.querySelector(".project-floating-header");
    const search = root.querySelector(".search-toggle");
    const theme = root.querySelector(".light-switch");
    return (
      Boolean(imageNeedsRefresh || mermaidNeedsRefresh) ||
      banner?.dataset.badgerAboutInitialized !== "1" ||
      navbar?.dataset.badgerNavbarInitialized !== "1" ||
      search?.dataset.badgerSearchInitialized !== "1" ||
      theme?.dataset.badgerThemeInitialized !== "1"
    );
  };

  const scheduleRefresh = () => {
    if (refreshScheduled || !needsRefresh()) return;
    refreshScheduled = true;
    const flush = () => {
      refreshScheduled = false;
      run();
    };
    if (typeof window.requestAnimationFrame === "function") {
      window.requestAnimationFrame(flush);
    } else {
      window.setTimeout(flush, 0);
    }
  };

  if (typeof window.MutationObserver === "function") {
    const observer = new window.MutationObserver(scheduleRefresh);
    observer.observe(document.documentElement, { childList: true, subtree: true });
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", run, { once: true });
  } else {
    run();
  }
})();

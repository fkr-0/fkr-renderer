import { setupAbout } from "./about.mjs";
import { setupArtPagination } from "./art.mjs";
import { SELECTORS, UI } from "./constants.mjs";
import { qa } from "./dom.mjs";
import { createScrollHandler } from "./navbar.mjs";
import { setupActiveNavigation } from "./navigation.mjs";
import { setupProjects } from "./projects.mjs";
import { setupSearch } from "./search.mjs";
import { initTheme, switchTheme } from "./theme.mjs";

const runtimes = new WeakMap();

function bindCurrentDom(runtime) {
  const { documentRef, windowRef, handleScroll, applyTheme, applyInitialTheme } = runtime;

  setupAbout({
    documentRef,
    selectors: SELECTORS,
    onAfterToggle: handleScroll,
  });

  setupSearch({
    documentRef,
    windowRef,
    selectors: SELECTORS,
  });

  setupActiveNavigation({ documentRef, windowRef });

  setupProjects({ documentRef, windowRef });

  setupArtPagination({
    documentRef,
    selectors: SELECTORS,
  });

  // A compact single-purpose route back to the full hero icon strip.
  qa(documentRef, ".project-header-jump-to-top").forEach((button) => {
    if (button.dataset.badgerJumpInitialized === "1") return;
    button.dataset.badgerJumpInitialized = "1";
    button.addEventListener("click", () => {
      const reducedMotion = windowRef.matchMedia?.("(prefers-reduced-motion: reduce)")?.matches;
      button.blur();
      windowRef.scrollTo?.({ top: 0, behavior: reducedMotion ? "instant" : "smooth" });
      handleScroll();
    });
  });

  qa(documentRef, SELECTORS.lightSwitch).forEach((el) => {
    if (el.dataset.badgerThemeInitialized === "1") return;
    el.dataset.badgerThemeInitialized = "1";
    el.addEventListener("click", applyTheme);
  });

  const navbar = documentRef.querySelector(SELECTORS.navbar);
  if (navbar && navbar.dataset.badgerNavbarInitialized !== "1") {
    navbar.dataset.badgerNavbarInitialized = "1";
    navbar.addEventListener("focusin", handleScroll);
    navbar.addEventListener("focusout", handleScroll);
    navbar.querySelectorAll("details").forEach((details) => {
      details.addEventListener("toggle", handleScroll);
    });
  }

  applyInitialTheme();
  handleScroll();
}

export function initBadger(documentRef = document, windowRef = window) {
  if (!documentRef || !windowRef) return;

  let runtime = runtimes.get(documentRef);

  if (!runtime) {
    const state = {
      isNavbarVisible: false,
      currentTheme: "light",
      keyboardNavigation: true,
    };

    const handleScroll = createScrollHandler({
      documentRef,
      selectors: SELECTORS,
      ui: UI,
      state,
    });

    const applyTheme = () => {
      switchTheme({
        documentRef,
        windowRef,
        selectors: SELECTORS,
        state,
        onThemeChanged: handleScroll,
      });
    };

    const applyInitialTheme = () => {
      initTheme({
        documentRef,
        windowRef,
        selectors: SELECTORS,
        state,
        onThemeChanged: handleScroll,
      });
    };

    runtime = { documentRef, windowRef, state, handleScroll, applyTheme, applyInitialTheme };
    runtimes.set(documentRef, runtime);
    documentRef.documentElement.dataset.badgerInitialized = "1";

    windowRef.addEventListener("scroll", handleScroll, { passive: true });
    windowRef.addEventListener("resize", handleScroll);
    windowRef.addEventListener("orientationchange", handleScroll);

    const reducedMotionQuery = windowRef.matchMedia?.("(prefers-reduced-motion: reduce)");
    if (typeof reducedMotionQuery?.addEventListener === "function") {
      reducedMotionQuery.addEventListener("change", handleScroll);
    } else if (typeof reducedMotionQuery?.addListener === "function") {
      reducedMotionQuery.addListener(handleScroll);
    }

    documentRef.addEventListener(
      "keydown",
      () => {
        state.keyboardNavigation = true;
      },
      true,
    );
    documentRef.addEventListener(
      "pointerdown",
      () => {
        state.keyboardNavigation = false;
      },
      true,
    );
  }

  bindCurrentDom(runtime);
  return runtime;
}

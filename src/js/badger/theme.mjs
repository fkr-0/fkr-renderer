import { q, qa } from "./dom.mjs";

const THEMES = ["light", "dark", "deep-dark"];

function normalizeTheme(theme) {
  return THEMES.includes(theme) ? theme : "light";
}

function syncThemeControlLabels({ documentRef, selectors, nextTheme }) {
  const followingTheme = nextThemeAfter(nextTheme);
  const label = `Theme: ${nextTheme}. Switch to ${followingTheme}.`;
  qa(documentRef, selectors.lightSwitch).forEach((el) => {
    el.setAttribute("aria-label", label);
    el.setAttribute("title", label);
  });
}

function muiColorScheme(theme) {
  return theme === "light" ? "light" : "dark";
}

function nextThemeAfter(theme) {
  const index = THEMES.indexOf(theme);
  return THEMES[(index + 1) % THEMES.length];
}

function readStoredTheme(windowRef) {
  try {
    return windowRef.localStorage.getItem("theme");
  } catch (_err) {
    return null;
  }
}

function syncLegacyThemeContainers({ documentRef, selectors, nextTheme }) {
  const showFirst = nextTheme === "light";
  const isNavbar = (el) =>
    el.classList.contains("nb") ||
    (typeof el.matches === "function" && el.matches(selectors.navbar));

  qa(documentRef, selectors.firstTheme).forEach((el) => {
    if (!isNavbar(el)) {
      el.style.display = showFirst ? "" : "none";
    }
  });

  qa(documentRef, selectors.secondTheme).forEach((el) => {
    if (!isNavbar(el)) {
      el.style.display = showFirst ? "none" : "";
    }
  });
}

function setThemeIcons({ documentRef, selectors, nextTheme }) {
  const lightEl = q(documentRef, selectors.lightIcon);
  const darkEl = q(documentRef, selectors.darkIcon);

  if (nextTheme !== "light") {
    if (lightEl) lightEl.style.display = "none";
    if (darkEl) darkEl.style.display = "block";
  } else {
    if (darkEl) darkEl.style.display = "none";
    if (lightEl) lightEl.style.display = "block";
  }
}

function applyTheme({ documentRef, windowRef, selectors, state, nextTheme, onThemeChanged }) {
  const normalizedTheme = normalizeTheme(nextTheme);
  const previousTheme =
    q(documentRef, selectors.runtimeRoot)?.getAttribute("data-fkr-theme") ??
    documentRef.documentElement.getAttribute("data-fkr-theme");

  const colorScheme = muiColorScheme(normalizedTheme);
  const devcardsDocument = windowRef?.location?.pathname?.startsWith("/devcards") === true;
  const runtimeRoot = q(documentRef, selectors.runtimeRoot);

  if (devcardsDocument) {
    // Devcards is a neutral review shell. Keep its document chrome light and
    // scope the persisted production theme to the mounted production preview.
    documentRef.documentElement.setAttribute("data-mui-color-scheme", "light");
    documentRef.documentElement.setAttribute("data-fkr-theme", "light");
    if (documentRef.body) {
      documentRef.body.setAttribute("data-mui-color-scheme", "light");
      documentRef.body.setAttribute("data-fkr-theme", "light");
    }
    if (runtimeRoot) {
      runtimeRoot.setAttribute("data-mui-color-scheme", colorScheme);
      runtimeRoot.setAttribute("data-fkr-theme", normalizedTheme);
    }
  } else {
    documentRef.documentElement.setAttribute("data-mui-color-scheme", colorScheme);
    documentRef.documentElement.setAttribute("data-fkr-theme", normalizedTheme);
    if (documentRef.body) {
      documentRef.body.setAttribute("data-mui-color-scheme", colorScheme);
      documentRef.body.setAttribute("data-fkr-theme", normalizedTheme);
    }
  }

  syncLegacyThemeContainers({ documentRef, selectors, nextTheme: normalizedTheme });
  setThemeIcons({ documentRef, selectors, nextTheme: normalizedTheme });
  syncThemeControlLabels({ documentRef, selectors, nextTheme: normalizedTheme });

  state.currentTheme = normalizedTheme;
  state.isNavbarVisible = false;

  try {
    windowRef.localStorage.setItem("theme", state.currentTheme);
  } catch (_err) {
    // ignore storage failures
  }

  if (typeof onThemeChanged === "function") {
    onThemeChanged();
  }
  if (previousTheme !== normalizedTheme && typeof windowRef?.CustomEvent === "function") {
    windowRef.dispatchEvent(
      new windowRef.CustomEvent("fkr:theme-changed", { detail: { theme: normalizedTheme } }),
    );
  }
}

export function initTheme({ documentRef, windowRef, selectors, state, onThemeChanged }) {
  const fromAttr = documentRef.documentElement.getAttribute("data-mui-color-scheme");
  const stored = readStoredTheme(windowRef);
  const initialTheme = normalizeTheme(stored || fromAttr || state.currentTheme);

  applyTheme({
    documentRef,
    windowRef,
    selectors,
    state,
    nextTheme: initialTheme,
    onThemeChanged,
  });
}

export function switchTheme({ documentRef, windowRef, selectors, state, onThemeChanged }) {
  const nextTheme = nextThemeAfter(state.currentTheme);
  applyTheme({
    documentRef,
    windowRef,
    selectors,
    state,
    nextTheme,
    onThemeChanged,
  });
}

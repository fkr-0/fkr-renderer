import { q, qa } from "./dom.mjs";

function fadeElements(banner, documentRef, selectors, toggled) {
  const transition = "opacity 0.45s ease";
  const groups = [
    qa(banner, selectors.navBarItems),
    qa(banner, selectors.navBarIcons),
    qa(banner, selectors.navBarTitle),
    qa(documentRef, selectors.contentBox),
  ];

  groups.forEach((els) => {
    els.forEach((el) => {
      el.style.transition = transition;
      el.style.opacity = toggled ? "0" : "1";
    });
  });
}

function setHeaderPanelState({ banner, documentRef, selectors, activePanel }) {
  const aboutOpen = activePanel === "about";
  const projectsOpen = activePanel === "projects";

  banner.classList.toggle("about-expanded", aboutOpen);
  banner.classList.toggle("projects-expanded", projectsOpen);

  qa(documentRef, selectors.aboutBar).forEach((bar) => {
    bar.classList.toggle("about-visible", aboutOpen);
    bar.setAttribute("aria-hidden", aboutOpen ? "false" : "true");
  });
  qa(documentRef, selectors.projectsBar).forEach((bar) => {
    bar.classList.toggle("project-panel-visible", projectsOpen);
    bar.setAttribute("aria-hidden", projectsOpen ? "false" : "true");
  });

  [
    ...qa(documentRef, selectors.aboutButton),
    ...qa(documentRef, selectors.compactAboutButton),
  ].forEach((button) => {
    button.setAttribute("aria-expanded", aboutOpen ? "true" : "false");
    button.setAttribute("aria-controls", "about-panel");
  });
  qa(documentRef, selectors.projectsButton).forEach((button) => {
    button.setAttribute("aria-expanded", projectsOpen ? "true" : "false");
    button.setAttribute("aria-controls", "projects-panel");
  });

  if (activePanel) {
    banner.style.opacity = "1";
    banner.style.transform = "translateY(0) scaleX(1)";
    banner.style.pointerEvents = "auto";
    banner.style.visibility = "visible";
  }
}

function activePanelElement(documentRef, selectors, activePanel) {
  if (activePanel === "about") return q(documentRef, selectors.aboutBar);
  if (activePanel === "projects") return q(documentRef, selectors.projectsBar);
  return null;
}

function getFocusableElements(documentRef, selectors, activePanel) {
  const panel = activePanelElement(documentRef, selectors, activePanel);
  if (!panel) return [];
  return Array.from(
    panel.querySelectorAll(
      'a[href], button:not([disabled]), input:not([disabled]), [tabindex]:not([tabindex="-1"])',
    ),
  );
}

function trapFocus(documentRef, selectors, activePanel, event) {
  const focusable = getFocusableElements(documentRef, selectors, activePanel);
  if (focusable.length === 0) return;

  const first = focusable[0];
  const last = focusable[focusable.length - 1];

  if (event.shiftKey) {
    if (documentRef.activeElement === first) {
      event.preventDefault();
      last.focus();
    }
  } else if (documentRef.activeElement === last) {
    event.preventDefault();
    first.focus();
  }
}

export function setupAbout({ documentRef, selectors, onAfterToggle }) {
  const banner = q(documentRef, selectors.banner);
  if (!banner) return;
  if (banner.dataset.badgerAboutInitialized === "1") return;

  banner.dataset.badgerAboutInitialized = "1";

  let activePanel = null;
  let previousBodyOverflow = "";
  let previouslyFocused = null;

  const toggle = (nextPanel) => {
    const resolvedPanel = activePanel === nextPanel ? null : nextPanel;
    if (resolvedPanel === activePanel) return;

    const wasClosed = activePanel === null;
    const willClose = resolvedPanel === null;

    if (wasClosed && resolvedPanel) {
      previouslyFocused = documentRef.activeElement;
      previousBodyOverflow = documentRef.body.style.overflow;
      documentRef.body.style.overflow = "hidden";
    }

    activePanel = resolvedPanel;
    fadeElements(banner, documentRef, selectors, Boolean(activePanel));
    setHeaderPanelState({
      banner,
      documentRef,
      selectors,
      activePanel,
    });

    if (activePanel) {
      const focusable = getFocusableElements(documentRef, selectors, activePanel);
      if (focusable.length > 0) {
        focusable[0].focus();
      }
    } else if (willClose) {
      documentRef.body.style.overflow = previousBodyOverflow;
      if (previouslyFocused && typeof previouslyFocused.focus === "function") {
        previouslyFocused.focus();
      }
    }

    if (typeof onAfterToggle === "function") {
      onAfterToggle();
    }
  };

  qa(documentRef, selectors.aboutButton).forEach((el) => {
    el.addEventListener("click", (event) => {
      event.preventDefault();
      toggle("about");
    });
  });

  // Compact About opens the same hero overlay; the /about URL remains a
  // server-rendered, accessible fallback when browser JavaScript is disabled.
  qa(documentRef, selectors.compactAboutButton).forEach((el) => {
    el.addEventListener("click", (event) => {
      event.preventDefault();
      documentRef.defaultView?.scrollTo?.(0, 0);
      toggle("about");
    });
  });

  qa(documentRef, selectors.projectsButton).forEach((el) => {
    el.addEventListener("click", (event) => {
      event.preventDefault();
      toggle("projects");
    });
  });

  qa(documentRef, selectors.backButton).forEach((el) => {
    el.addEventListener("click", (event) => {
      event.preventDefault();
      event.stopPropagation();
      toggle(null);
    });
  });

  qa(documentRef, selectors.projectsBackButton).forEach((el) => {
    el.addEventListener("click", (event) => {
      event.preventDefault();
      event.stopPropagation();
      toggle(null);
    });
  });

  documentRef.addEventListener("keydown", (event) => {
    if (!activePanel) return;
    if (event.key === "Escape") {
      event.preventDefault();
      toggle(null);
    }
    if (event.key === "Tab") {
      trapFocus(documentRef, selectors, activePanel, event);
    }
  });

  banner.addEventListener("click", (event) => {
    if (!activePanel) return;
    const target = event.target;
    const panel = activePanelElement(documentRef, selectors, activePanel);
    if (panel?.contains(target) && target !== panel) {
      return;
    }
    if (
      target.closest(
        "#about-back-button, .project-panel-back, .about-icon-column a, .about-icon-column button, .menu-item-about, .menu-item-projects, .light-switch, .search-toggle, #site-search-input",
      )
    ) {
      return;
    }
    toggle(null);
  });

  // Deep links to /about should open the same overlay automatically.
  // Static /about content remains in the HTML for crawlers and no-JS visitors.
  const route = documentRef.defaultView?.location?.pathname?.replace(/\/+$/, "") || "/";
  if (route === "/about") {
    toggle("about");
  } else {
    setHeaderPanelState({ banner, documentRef, selectors, activePanel: null });
  }
}

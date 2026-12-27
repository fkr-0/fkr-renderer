import { BREAKPOINTS } from "./constants.mjs";
import { q } from "./dom.mjs";

const HEADER_HANDOFF_THRESHOLD = 0.5;

function clamp01(value) {
  return Math.max(0, Math.min(1, value));
}

function prefersReducedMotion(windowRef) {
  return windowRef?.matchMedia?.("(prefers-reduced-motion: reduce)")?.matches === true;
}

function setInteractionState(element, interactive) {
  if (!element) return;

  element.setAttribute("aria-hidden", interactive ? "false" : "true");
  if (interactive) {
    element.removeAttribute("inert");
  } else {
    element.setAttribute("inert", "");
  }
}

function motionProgress(progress, reducedMotion) {
  if (!reducedMotion) return progress;
  return progress >= HEADER_HANDOFF_THRESHOLD ? 1 : 0;
}

export function getBannerBottom(documentRef, bannerSelector) {
  const banner = q(documentRef, bannerSelector);
  return banner ? banner.getBoundingClientRect().bottom : 0;
}

function getNavbarProgress({ documentRef, selectors, ui }) {
  const title = q(documentRef, selectors.bannerTitle);
  const fadeDistance = Math.max(1, ui.navbarFadeDistance || ui.navbarHeight);

  if (title) {
    const titleRect = title.getBoundingClientRect();
    return clamp01((fadeDistance - titleRect.bottom) / fadeDistance);
  }

  const bannerBottom = getBannerBottom(documentRef, selectors.banner);
  return clamp01((ui.navbarHeight - bannerBottom) / fadeDistance);
}

export function toggleNavbarDisplay(
  documentRef,
  navbarSelector,
  progressOrShow,
  interactiveOverride,
) {
  const navbar = q(documentRef, navbarSelector);
  if (!navbar || !navbar.style) return;
  const progress =
    typeof progressOrShow === "number" ? clamp01(progressOrShow) : progressOrShow ? 1 : 0;
  const interactive =
    typeof interactiveOverride === "boolean"
      ? interactiveOverride
      : progress >= HEADER_HANDOFF_THRESHOLD;

  const reducedMotion = prefersReducedMotion(documentRef.defaultView);
  const navScaleX = reducedMotion ? 1 : 0.94 + progress * 0.06;
  navbar.style.display = "flex";
  navbar.style.opacity = progress.toFixed(3);
  navbar.style.visibility = progress > 0.01 || interactive ? "visible" : "hidden";
  navbar.style.pointerEvents = interactive ? "auto" : "none";
  navbar.style.transform = reducedMotion
    ? "none"
    : `translateY(${Math.round((1 - progress) * -8)}px) scaleX(${navScaleX.toFixed(3)})`;
  navbar.style.transformOrigin = "center top";
  setInteractionState(navbar, interactive);
}

function updateBannerTransition(documentRef, selectors, progress, interactive) {
  const banner = q(documentRef, selectors.banner);
  if (!banner || !banner.style) return;

  setInteractionState(banner, interactive);
  banner.style.pointerEvents = interactive ? "auto" : "none";
  banner.style.visibility = progress >= 0.999 && !interactive ? "hidden" : "visible";

  if (
    banner.classList.contains("about-expanded") ||
    banner.classList.contains("projects-expanded")
  ) {
    banner.style.visibility = "visible";
    return;
  }

  const windowRef = documentRef.defaultView;
  const viewportWidth =
    documentRef.documentElement?.clientWidth || windowRef?.innerWidth || Number.POSITIVE_INFINITY;
  const reducedMotion = prefersReducedMotion(windowRef);
  const requestedBannerScaleX = viewportWidth <= BREAKPOINTS.compact ? 1 : 1 + progress * 0.08;
  const bannerWidth = banner.clientWidth || banner.getBoundingClientRect().width;
  const viewportScaleLimit =
    Number.isFinite(viewportWidth) && bannerWidth > 0
      ? Math.max(1, (viewportWidth - 2) / bannerWidth)
      : requestedBannerScaleX;
  const bannerScaleX = Math.min(requestedBannerScaleX, viewportScaleLimit);
  banner.style.opacity = (1 - progress).toFixed(3);
  banner.style.transform = reducedMotion
    ? "none"
    : `translateY(${Math.round(progress * -6)}px) scaleX(${bannerScaleX.toFixed(3)})`;
  banner.style.transformOrigin = "center top";
}

export function createScrollHandler({ documentRef, selectors, ui, state }) {
  const windowRef = documentRef.defaultView;
  let scheduledFrame = null;

  const update = () => {
    const progress = getNavbarProgress({ documentRef, selectors, ui });
    const navbar = q(documentRef, selectors.navbar);
    const banner = q(documentRef, selectors.banner);
    const activeElement = documentRef.activeElement;
    const navbarHasFocus = Boolean(navbar && activeElement && navbar.contains(activeElement));
    const bannerHasFocus = Boolean(banner && activeElement && banner.contains(activeElement));
    const navbarMenuOpen = Boolean(navbar?.querySelector?.("details[open]"));
    const bannerExpanded = Boolean(
      banner?.classList?.contains("about-expanded") ||
        banner?.classList?.contains("projects-expanded"),
    );
    const keyboardFocus = state.keyboardNavigation !== false;
    const navbarKeyboardFocus = navbarHasFocus && keyboardFocus;
    const bannerKeyboardFocus = bannerHasFocus && keyboardFocus;
    const reducedMotion = prefersReducedMotion(windowRef);

    let navbarInteractive = progress >= HEADER_HANDOFF_THRESHOLD;
    let visualProgress = motionProgress(progress, reducedMotion);

    // Keyboard focus deliberately pins its owning header. Pointer/touch focus
    // does not: closing a disclosure must allow reverse scroll to hand
    // interaction back to the hero instead of stranding a stale focus target.
    if (navbarKeyboardFocus || navbarMenuOpen) {
      navbarInteractive = true;
      visualProgress = 1;
    } else if (bannerKeyboardFocus || bannerExpanded) {
      navbarInteractive = false;
      visualProgress = 0;
    }

    if (
      !keyboardFocus &&
      typeof activeElement?.blur === "function" &&
      ((navbarHasFocus && !navbarInteractive) || (bannerHasFocus && navbarInteractive))
    ) {
      activeElement.blur();
    }

    state.isNavbarVisible = navbarInteractive;
    toggleNavbarDisplay(documentRef, selectors.navbar, visualProgress, navbarInteractive);
    updateBannerTransition(documentRef, selectors, visualProgress, !navbarInteractive);
  };

  return function handleScroll() {
    if (typeof windowRef?.requestAnimationFrame !== "function") {
      update();
      return;
    }
    if (scheduledFrame !== null) return;
    scheduledFrame = windowRef.requestAnimationFrame(() => {
      scheduledFrame = null;
      update();
    });
  };
}

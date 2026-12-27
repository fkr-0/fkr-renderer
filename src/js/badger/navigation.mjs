import { qa } from "./dom.mjs";

function normalizePath(pathname) {
  const normalized = (pathname || "/").replace(/\/+$/, "");
  return normalized || "/";
}

export function setupActiveNavigation({ documentRef, windowRef }) {
  const currentPath = normalizePath(windowRef?.location?.pathname);
  const origin = windowRef?.location?.origin;

  qa(documentRef, ".site-nav-link[href]").forEach((element) => {
    const href = element.getAttribute("href");
    if (!href || href.startsWith("#")) return;

    let target;
    try {
      target = new URL(href, origin);
    } catch {
      return;
    }
    if (target.origin !== origin) return;

    const targetPath = normalizePath(target.pathname);
    const exact = currentPath === targetPath;
    const section = targetPath !== "/" && currentPath.startsWith(`${targetPath}/`);
    if (!exact && !section) return;

    element.classList.add("is-active");
    element.setAttribute("aria-current", exact ? "page" : "location");
  });
}

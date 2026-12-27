import { q, qa } from "./dom.mjs";

export function setupArtPagination({ documentRef, selectors }) {
  const gallery = q(documentRef, selectors.artGallery);
  const prev = q(documentRef, selectors.artPagePrev);
  const next = q(documentRef, selectors.artPageNext);
  const indicator = q(documentRef, selectors.artPageIndicator);

  if (!gallery || !prev || !next || !indicator) return;
  if (gallery.dataset.badgerPaginationInitialized === "1") return;
  gallery.dataset.badgerPaginationInitialized = "1";

  const items = qa(gallery, selectors.artGalleryItem);
  const pageSize = Number.parseInt(gallery.dataset.pageSize || "9", 10);
  const totalPages = Math.max(1, Math.ceil(items.length / pageSize));
  let page = 1;

  const render = () => {
    const start = (page - 1) * pageSize;
    const end = start + pageSize;

    items.forEach((item, index) => {
      item.style.display = index >= start && index < end ? "block" : "none";
    });

    indicator.textContent = `${page} / ${totalPages}`;
    prev.disabled = page <= 1;
    next.disabled = page >= totalPages;
    prev.style.display = totalPages > 1 ? "inline-flex" : "none";
    next.style.display = totalPages > 1 ? "inline-flex" : "none";
    indicator.style.display = totalPages > 1 ? "inline-flex" : "none";
  };

  prev.addEventListener("click", () => {
    page = Math.max(1, page - 1);
    render();
  });

  next.addEventListener("click", () => {
    page = Math.min(totalPages, page + 1);
    render();
  });

  render();
}

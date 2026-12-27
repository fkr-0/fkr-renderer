const states = new WeakMap();

function createLightbox(documentRef) {
  const overlay = documentRef.createElement("div");
  overlay.id = "image-lightbox";
  overlay.className = "image-lightbox";
  overlay.hidden = true;
  overlay.setAttribute("aria-hidden", "true");
  overlay.setAttribute("role", "dialog");
  overlay.setAttribute("aria-modal", "true");
  overlay.setAttribute("aria-label", "Image viewer");
  overlay.innerHTML = [
    '<button class="image-lightbox__close" type="button" aria-label="Close image viewer">×</button>',
    '<button class="image-lightbox__previous" type="button" aria-label="Previous image">‹</button>',
    '<figure class="image-lightbox__figure">',
    '<img class="image-lightbox__image" alt="" />',
    '<figcaption class="image-lightbox__caption"></figcaption>',
    "</figure>",
    '<button class="image-lightbox__next" type="button" aria-label="Next image">›</button>',
  ].join("");
  documentRef.body.appendChild(overlay);
  return overlay;
}

function focusableControls(state) {
  return [state.closeButton, state.previousButton, state.nextButton].filter(
    (element) => element && !element.disabled && !element.hidden,
  );
}

function imageData(link) {
  const embeddedImage = link.querySelector("img");
  return {
    src: link.getAttribute("href") || embeddedImage?.currentSrc || embeddedImage?.src || "",
    alt: link.dataset.imageAlt || embeddedImage?.alt || "",
    caption: link.dataset.imageCaption || embeddedImage?.alt || "",
  };
}

function renderIndex(state, index) {
  if (state.links.length === 0) return;
  const normalizedIndex = (index + state.links.length) % state.links.length;
  const data = imageData(state.links[normalizedIndex]);
  state.index = normalizedIndex;
  state.image.src = data.src;
  state.image.alt = data.alt;
  state.caption.textContent = data.caption;
  state.caption.hidden = !data.caption;
  const hasMultiple = state.links.length > 1;
  state.previousButton.disabled = !hasMultiple;
  state.nextButton.disabled = !hasMultiple;
  state.overlay.dataset.imageIndex = String(normalizedIndex);
  state.overlay.dataset.imageCount = String(state.links.length);
}

function closeLightbox(state) {
  if (state.overlay.hidden) return;
  state.overlay.hidden = true;
  state.overlay.setAttribute("aria-hidden", "true");
  state.documentRef.body.style.overflow = state.previousOverflow;
  state.image.removeAttribute("src");
  const restoreTarget = state.lastActive;
  state.lastActive = null;
  if (restoreTarget?.isConnected && typeof restoreTarget.focus === "function") {
    restoreTarget.focus();
  }
}

function openLightbox(state, link) {
  const index = state.links.indexOf(link);
  if (index < 0) return;
  state.lastActive = state.documentRef.activeElement;
  state.previousOverflow = state.documentRef.body.style.overflow;
  renderIndex(state, index);
  state.overlay.hidden = false;
  state.overlay.setAttribute("aria-hidden", "false");
  state.documentRef.body.style.overflow = "hidden";
  state.closeButton.focus();
}

function onKeyDown(state, event) {
  if (state.overlay.hidden) return;
  if (event.key === "Escape") {
    event.preventDefault();
    closeLightbox(state);
    return;
  }
  if (event.key === "ArrowLeft") {
    event.preventDefault();
    renderIndex(state, state.index - 1);
    return;
  }
  if (event.key === "ArrowRight") {
    event.preventDefault();
    renderIndex(state, state.index + 1);
    return;
  }
  if (event.key !== "Tab") return;

  const controls = focusableControls(state);
  if (controls.length === 0) return;
  const first = controls[0];
  const last = controls[controls.length - 1];
  if (event.shiftKey && state.documentRef.activeElement === first) {
    event.preventDefault();
    last.focus();
  } else if (!event.shiftKey && state.documentRef.activeElement === last) {
    event.preventDefault();
    first.focus();
  }
}

function createState(documentRef, windowRef) {
  const overlay = createLightbox(documentRef);
  const state = {
    documentRef,
    windowRef,
    overlay,
    image: overlay.querySelector(".image-lightbox__image"),
    caption: overlay.querySelector(".image-lightbox__caption"),
    closeButton: overlay.querySelector(".image-lightbox__close"),
    previousButton: overlay.querySelector(".image-lightbox__previous"),
    nextButton: overlay.querySelector(".image-lightbox__next"),
    links: [],
    index: 0,
    lastActive: null,
    previousOverflow: "",
  };

  state.closeButton.addEventListener("click", () => closeLightbox(state));
  state.previousButton.addEventListener("click", () => renderIndex(state, state.index - 1));
  state.nextButton.addEventListener("click", () => renderIndex(state, state.index + 1));
  overlay.addEventListener("click", (event) => {
    if (event.target === overlay) closeLightbox(state);
  });
  overlay.addEventListener("keydown", (event) => onKeyDown(state, event));
  return state;
}

export function setupImageLightbox({ documentRef = document, windowRef = window } = {}) {
  if (!documentRef?.body || !windowRef) return;

  const links = Array.from(documentRef.querySelectorAll("[data-image-lightbox]"));
  if (links.length === 0) return;

  let state = states.get(documentRef);
  if (!state) {
    state = createState(documentRef, windowRef);
    states.set(documentRef, state);
  }
  state.links = links;

  links.forEach((link) => {
    if (link.dataset.badgerImageInitialized === "1") return;
    link.dataset.badgerImageInitialized = "1";
    link.addEventListener("click", (event) => {
      if (
        event.defaultPrevented ||
        event.button !== 0 ||
        event.metaKey ||
        event.ctrlKey ||
        event.shiftKey ||
        event.altKey
      ) {
        return;
      }
      event.preventDefault();
      openLightbox(state, link);
    });
  });

  return state;
}

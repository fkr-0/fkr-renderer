export function q(documentRef, selector) {
  return documentRef.querySelector(selector);
}

export function qa(documentRef, selector) {
  return Array.from(documentRef.querySelectorAll(selector));
}

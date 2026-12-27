const VALID_GITHUB_REPO = /^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/;
const showcaseStates = new WeakMap();

function projectCards(group) {
  const grid = group.querySelector(".projects-card-grid");
  if (!grid) return [];
  return Array.from(grid.children).filter((child) => child.classList.contains("project-card"));
}

function compareText(a, b) {
  return String(a || "").localeCompare(String(b || ""), undefined, { sensitivity: "base" });
}

function updatedMillis(card) {
  const parsed = Date.parse(card.dataset.projectUpdated || "");
  return Number.isFinite(parsed) ? parsed : 0;
}

function compareCards(left, right, sortKey) {
  if (sortKey === "name") {
    return compareText(left.dataset.projectName, right.dataset.projectName);
  }
  if (sortKey === "updated") {
    const byUpdated = updatedMillis(right) - updatedMillis(left);
    return byUpdated || compareText(left.dataset.projectName, right.dataset.projectName);
  }
  const byGroup =
    Number(left.dataset.projectOriginalGroupOrder) -
    Number(right.dataset.projectOriginalGroupOrder);
  if (byGroup) return byGroup;
  return Number(left.dataset.projectOriginalOrder) - Number(right.dataset.projectOriginalOrder);
}

function buildShowcaseState(root) {
  const groups = Array.from(root.querySelectorAll("[data-project-group='true']"));
  const cards = [];
  groups.forEach((group, groupIndex) => {
    group.dataset.projectOriginalOrder = String(groupIndex);
    projectCards(group).forEach((card, cardIndex) => {
      card.dataset.projectOriginalGroupOrder = String(groupIndex);
      card.dataset.projectOriginalOrder = String(cardIndex);
      if (!card.dataset.projectCategory) {
        card.dataset.projectCategory = group.dataset.projectCategory || "other";
      }
      cards.push(card);
    });
  });

  const firstGrid = groups[0]?.querySelector(".projects-card-grid");
  const sortedGrid = firstGrid ? firstGrid.cloneNode(false) : null;
  if (sortedGrid) {
    sortedGrid.classList.add("projects-sorted-grid");
    sortedGrid.dataset.projectSortedGrid = "true";
    sortedGrid.hidden = true;
    groups[0].before(sortedGrid);
  }

  const state = {
    root,
    groups,
    cards,
    sortedGrid,
    category: "all",
    sortKey: "category",
  };
  showcaseStates.set(root, state);
  return state;
}

function restoreCategoryView(state) {
  state.sortedGrid?.replaceChildren();
  if (state.sortedGrid) state.sortedGrid.hidden = true;

  state.groups.forEach((group) => {
    const category = group.dataset.projectCategory || "other";
    const grid = group.querySelector(".projects-card-grid");
    state.cards
      .filter((card) => card.dataset.projectCategory === category)
      .sort((left, right) => compareCards(left, right, "category"))
      .forEach((card) => {
        card.hidden = false;
        grid?.appendChild(card);
      });
    group.hidden = state.category !== "all" && category !== state.category;
  });
}

function renderFlatView(state) {
  if (!state.sortedGrid) return;
  state.groups.forEach((group) => {
    group.hidden = true;
  });

  const sorted = [...state.cards].sort((left, right) => compareCards(left, right, state.sortKey));
  sorted.forEach((card) => {
    card.hidden = state.category !== "all" && card.dataset.projectCategory !== state.category;
    state.sortedGrid.appendChild(card);
  });
  state.sortedGrid.hidden = false;
}

function renderShowcase(state) {
  if (state.sortKey === "category") {
    restoreCategoryView(state);
  } else {
    renderFlatView(state);
  }
}

function applyFilter(root, category) {
  const state = showcaseStates.get(root);
  if (!state) return;
  state.category = category;

  root.querySelectorAll("[data-project-filter]").forEach((button) => {
    button.setAttribute(
      "aria-pressed",
      button.dataset.projectFilter === category ? "true" : "false",
    );
  });
  renderShowcase(state);
}

function applySort(root, sortKey) {
  const state = showcaseStates.get(root);
  if (!state) return;
  state.sortKey = sortKey;
  renderShowcase(state);
}

function setupControls(root) {
  const controls = root.querySelector("[data-project-controls='true']");
  if (!controls) return;

  const state = buildShowcaseState(root);
  controls.style.display = "flex";
  const staticNavigation = root.querySelector(".projects-category-navigation");
  if (staticNavigation) {
    staticNavigation.style.display = "none";
  }

  root.querySelectorAll("[data-project-filter]").forEach((button) => {
    button.addEventListener("click", () =>
      applyFilter(root, button.dataset.projectFilter || "all"),
    );
  });

  const sortControl = root.querySelector("[data-project-sort-control='true']");
  if (sortControl) {
    sortControl.addEventListener("change", () => applySort(root, sortControl.value));
  }

  renderShowcase(state);
}

function compactStars(value) {
  if (!Number.isFinite(value)) return null;
  if (value < 1000) return String(value);
  return new Intl.NumberFormat(undefined, {
    notation: "compact",
    maximumFractionDigits: 1,
  }).format(value);
}

function commitDay(value) {
  if (typeof value !== "string" || value.length < 10) return null;
  return value.slice(0, 10);
}

async function githubStats(windowRef, repo) {
  const fetchImpl = windowRef?.fetch?.bind(windowRef);
  if (!fetchImpl || !VALID_GITHUB_REPO.test(repo)) return null;

  const base = `https://api.github.com/repos/${repo}`;
  const [repoResult, commitResult] = await Promise.allSettled([
    fetchImpl(base, { headers: { Accept: "application/vnd.github+json" } }),
    fetchImpl(`${base}/commits?per_page=1`, { headers: { Accept: "application/vnd.github+json" } }),
  ]);

  let stars = null;
  let updated = null;

  if (repoResult.status === "fulfilled" && repoResult.value?.ok) {
    try {
      const body = await repoResult.value.json();
      stars = Number(body?.stargazers_count);
    } catch {
      stars = null;
    }
  }

  if (commitResult.status === "fulfilled" && commitResult.value?.ok) {
    try {
      const body = await commitResult.value.json();
      const entry = Array.isArray(body) ? body[0] : null;
      updated = entry?.commit?.committer?.date || entry?.commit?.author?.date || null;
    } catch {
      updated = null;
    }
  }

  if (!Number.isFinite(stars) && !updated) return null;
  return { stars: Number.isFinite(stars) ? stars : null, updated };
}

function applyGithubStats(element, stats) {
  if (!stats) {
    element.dataset.githubStats = "fallback";
    return;
  }

  const stars = compactStars(stats.stars);
  if (stars !== null) {
    const node = element.querySelector("[data-project-stat='stars']");
    if (node) node.textContent = `Stars ${stars}`;
  }

  const updated = commitDay(stats.updated);
  if (updated) {
    const node = element.querySelector("[data-project-stat='updated']");
    if (node) {
      node.textContent = updated;
      node.setAttribute("datetime", stats.updated);
    }
    element.dataset.projectUpdated = stats.updated;
  }

  element.dataset.githubStats = "live";
}

function setupLiveStats(documentRef, windowRef) {
  const elements = Array.from(
    documentRef.querySelectorAll(
      "[data-project-live-stats='true'][data-github-repo], [data-project-live-stats='true'] [data-github-repo]",
    ),
  ).filter(
    (element) =>
      VALID_GITHUB_REPO.test(element.dataset.githubRepo || "") && !element.dataset.githubStats,
  );
  if (elements.length === 0) return;

  const cache = new Map();
  const load = (element) => {
    if (element.dataset.githubStats && element.dataset.githubStats !== "queued") return;
    const repo = element.dataset.githubRepo;
    element.dataset.githubStats = "loading";

    let pending = cache.get(repo);
    if (!pending) {
      pending = githubStats(windowRef, repo).catch(() => null);
      cache.set(repo, pending);
    }

    pending.then((stats) => applyGithubStats(element, stats));
  };

  if (typeof windowRef?.IntersectionObserver === "function") {
    const observer = new windowRef.IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;
          observer.unobserve(entry.target);
          load(entry.target);
        });
      },
      { rootMargin: "240px" },
    );
    elements.forEach((element) => {
      element.dataset.githubStats = "queued";
      observer.observe(element);
    });
  } else {
    elements.forEach(load);
  }
}

export function setupProjects({ documentRef = document, windowRef = window } = {}) {
  if (!documentRef) return;

  documentRef.querySelectorAll("[data-project-showcase='1']").forEach((root) => {
    if (root.dataset.badgerProjectsInitialized === "1") return;
    root.dataset.badgerProjectsInitialized = "1";
    setupControls(root);
  });

  setupLiveStats(documentRef, windowRef);
}

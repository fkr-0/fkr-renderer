const configuredApis = new WeakMap();
let diagramSerial = 0;

function activeTheme(documentRef) {
  // Devcards hosts a separately-themed renderer within a light review shell.
  const devcards = documentRef.defaultView?.location?.pathname?.startsWith("/devcards");
  const scoped = documentRef.querySelector(".site-toolbar-shell")?.getAttribute("data-fkr-theme");
  const documentTheme = documentRef.documentElement?.getAttribute("data-fkr-theme");
  const theme = (devcards && scoped) || documentTheme;
  return theme === "deep-dark" || theme === "dark" ? theme : "light";
}

function mermaidOptions(theme) {
  const base = {
    startOnLoad: false,
    securityLevel: "strict",
    suppressErrorRendering: true,
  };
  if (theme === "deep-dark") {
    return {
      ...base,
      theme: "base",
      themeVariables: {
        background: "#101622",
        primaryColor: "#23364c",
        primaryTextColor: "#f1f6ff",
        primaryBorderColor: "#80b0d1",
        secondaryColor: "#1b3042",
        secondaryTextColor: "#eaf4ff",
        secondaryBorderColor: "#6aa1b0",
        tertiaryColor: "#192637",
        tertiaryTextColor: "#f1f6ff",
        tertiaryBorderColor: "#577e9f",
        lineColor: "#9dc4df",
        textColor: "#eaf2ff",
        clusterBkg: "#162334",
        clusterBorder: "#7894b6",
        noteBkgColor: "#24344d",
        noteTextColor: "#f1f6ff",
        fontFamily: "system-ui, sans-serif",
      },
    };
  }
  return { ...base, theme: theme === "dark" ? "dark" : "neutral" };
}
let mermaidModulePromise = null;

async function loadMermaidApi() {
  if (!mermaidModulePromise) {
    mermaidModulePromise = import("/assets/js/mermaid/mermaid-runtime.js").then(
      (module) => module.default,
    );
  }
  return mermaidModulePromise;
}

function configureMermaid(mermaidApi, theme) {
  if (!mermaidApi || configuredApis.get(mermaidApi) === theme) return;
  mermaidApi.initialize(mermaidOptions(theme));
  configuredApis.set(mermaidApi, theme);
}

function diagramSource(container) {
  return container.querySelector("pre.mermaid-source code")?.textContent?.trim() ?? "";
}

function showRenderError(container, documentRef) {
  if (container.querySelector(".mermaid-diagram__error")) return;
  const message = documentRef.createElement("p");
  message.className = "mermaid-diagram__error";
  message.setAttribute("role", "status");
  message.textContent = "Diagram rendering failed; Mermaid source is shown below.";
  container.prepend(message);
}

export async function renderMermaidDiagrams({ documentRef = document, mermaidApi = null } = {}) {
  const pending = [...documentRef.querySelectorAll('[data-mermaid-diagram="pending"]')];
  if (pending.length === 0) return 0;

  // Claim nodes before asynchronous loading. Parallel enhancement runs must
  // never append multiple source disclosures to a single diagram.
  pending.forEach((container) => {
    container.dataset.mermaidDiagram = "loading";
  });

  const api = mermaidApi ?? (await loadMermaidApi());
  const theme = activeTheme(documentRef);
  configureMermaid(api, theme);
  let rendered = 0;

  for (const container of pending) {
    const sourceBlock = container.querySelector("pre.mermaid-source");
    const source = diagramSource(container);
    if (!sourceBlock || !source) {
      container.dataset.mermaidDiagram = "error";
      container.setAttribute("aria-busy", "false");
      showRenderError(container, documentRef);
      continue;
    }

    container.dataset.mermaidDiagram = "rendering";

    try {
      const id = `fkr-mermaid-${++diagramSerial}`;
      const result = await api.render(id, source);
      const canvas = documentRef.createElement("div");
      canvas.className = "mermaid-diagram__canvas";
      canvas.setAttribute("role", "img");
      canvas.setAttribute("aria-label", container.dataset.mermaidLabel || "Mermaid diagram");
      canvas.innerHTML = result.svg;
      container.prepend(canvas);

      const details = documentRef.createElement("details");
      details.className = "mermaid-diagram__source";
      const summary = documentRef.createElement("summary");
      summary.textContent = "Diagram source";
      details.append(summary, sourceBlock);
      container.append(details);

      result.bindFunctions?.(canvas);
      container.dataset.mermaidDiagram = "rendered";
      container.dataset.mermaidTheme = theme;
      container.setAttribute("aria-busy", "false");
      rendered += 1;
    } catch (_error) {
      container.dataset.mermaidDiagram = "error";
      container.setAttribute("aria-busy", "false");
      showRenderError(container, documentRef);
    }
  }

  // A user may switch themes while a Mermaid render is awaiting its SVG.
  // Reconcile after completion, rather than leaving a stale light diagram.
  if (
    [...documentRef.querySelectorAll('[data-mermaid-diagram="rendered"]')].some(
      (container) => container.dataset.mermaidTheme !== activeTheme(documentRef),
    )
  ) {
    await refreshMermaidTheme({ documentRef, mermaidApi: api });
  }

  return rendered;
}

export async function refreshMermaidTheme({ documentRef = document, mermaidApi = null } = {}) {
  const theme = activeTheme(documentRef);
  let stale = false;
  for (const container of documentRef.querySelectorAll(".mermaid-diagram")) {
    if (container.dataset.mermaidDiagram !== "rendered") continue;
    if (container.dataset.mermaidTheme === theme) continue;
    const details = container.querySelector(".mermaid-diagram__source");
    const source = details?.querySelector("pre.mermaid-source");
    if (!source) continue;
    details.replaceWith(source);
    container.querySelector(".mermaid-diagram__canvas")?.remove();
    container.dataset.mermaidDiagram = "pending";
    container.setAttribute("aria-busy", "true");
    stale = true;
  }
  if (stale) return renderMermaidDiagrams({ documentRef, mermaidApi });
  return 0;
}

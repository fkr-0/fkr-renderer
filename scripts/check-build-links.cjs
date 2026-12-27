const fs = require("node:fs");
const path = require("node:path");
const { JSDOM } = require("jsdom");

const repoRoot = path.resolve(__dirname, "..");
const buildRoot = path.join(repoRoot, "build");
const { origin: siteOrigin, base, prefix } = require("./site-url.cjs");

function collectHtmlFiles(directory, files = []) {
  for (const entry of fs.readdirSync(directory, { withFileTypes: true })) {
    const entryPath = path.join(directory, entry.name);
    if (entry.isDirectory()) collectHtmlFiles(entryPath, files);
    else if (entry.isFile() && entry.name.endsWith(".html")) files.push(entryPath);
  }
  return files;
}

function pageUrl(file) {
  const relative = path.relative(buildRoot, file).split(path.sep).join("/");
  if (relative === "index.html") return `${base}/`;
  return `${base}/${relative.replace(/index\.html$/, "")}`;
}

function decodedPathname(pathname) {
  try {
    return decodeURIComponent(pathname);
  } catch {
    return pathname;
  }
}

function localCandidates(pathname) {
  const clean = decodedPathname(pathname).replace(/^\/+/, "");
  const exact = path.join(buildRoot, clean);
  return [exact, path.join(exact, "index.html"), `${exact}.html`];
}

function resolveLocalPath(url) {
  if (!url.pathname.startsWith(prefix + "/")) return null;
  return localCandidates(url.pathname.slice(prefix.length)).find((candidate) => fs.existsSync(candidate)) || null;
}

function htmlTarget(resolvedPath) {
  if (!resolvedPath) return null;
  if (fs.statSync(resolvedPath).isDirectory()) {
    const indexPath = path.join(resolvedPath, "index.html");
    return fs.existsSync(indexPath) ? indexPath : null;
  }
  return resolvedPath.endsWith(".html") ? resolvedPath : null;
}

function collectDocumentRefs(documentRef) {
  const refs = [];
  for (const element of documentRef.querySelectorAll("[href], [src]")) {
    for (const attribute of ["href", "src"]) {
      if (element.hasAttribute(attribute)) {
        refs.push({
          tag: element.tagName.toLowerCase(),
          attribute,
          value: element.getAttribute(attribute),
        });
      }
    }
  }
  for (const element of documentRef.querySelectorAll("[srcset]")) {
    for (const candidate of element.getAttribute("srcset").split(",")) {
      const value = candidate.trim().split(/\s+/)[0];
      if (value) refs.push({ tag: element.tagName.toLowerCase(), attribute: "srcset", value });
    }
  }
  return refs;
}

function ignoredReference(value) {
  return (
    !value ||
    value === "#" ||
    /^(?:mailto:|tel:|data:|javascript:|blob:)/i.test(value)
  );
}

function fragmentExists(documentRef, hash) {
  let fragment = hash.slice(1);
  try {
    fragment = decodeURIComponent(fragment);
  } catch {
    // Keep the encoded fragment for malformed-but-still-checkable source URLs.
  }
  if (!fragment) return true;
  if (documentRef.getElementById(fragment)) return true;
  return Array.from(documentRef.querySelectorAll("[name]")).some(
    (element) => element.getAttribute("name") === fragment,
  );
}

function auditHtml(htmlFiles) {
  const problems = [];
  const documentCache = new Map();
  let checked = 0;

  const readDocument = (file) => {
    if (!documentCache.has(file)) {
      documentCache.set(file, new JSDOM(fs.readFileSync(file, "utf8")).window.document);
    }
    return documentCache.get(file);
  };

  for (const file of htmlFiles) {
    const documentRef = readDocument(file);
    for (const ref of collectDocumentRefs(documentRef)) {
      const raw = String(ref.value || "").trim();
      if (ignoredReference(raw)) continue;

      let url;
      try {
        url = new URL(raw, pageUrl(file));
      } catch {
        problems.push({ file, ...ref, reason: "invalid URL" });
        continue;
      }
      if (url.origin !== siteOrigin) continue;
      // Absolute links to sibling Pages projects are external to this artifact.
      if (prefix && raw.startsWith(siteOrigin + "/") && !url.pathname.startsWith(prefix + "/")) continue;

      checked += 1;
      const resolved = resolveLocalPath(url);
      if (!resolved) {
        problems.push({ file, ...ref, reason: `missing ${url.pathname}` });
        continue;
      }

      if (url.hash && url.hash !== "#") {
        const targetFile = htmlTarget(resolved);
        if (targetFile && !fragmentExists(readDocument(targetFile), url.hash)) {
          problems.push({
            file,
            ...ref,
            reason: `missing fragment ${url.pathname}${url.hash}`,
          });
        }
      }
    }
  }
  return { problems, checked };
}

function auditCss() {
  const cssFile = path.join(buildRoot, "assets", "css", "style.css");
  if (!fs.existsSync(cssFile)) return { problems: [], checked: 0 };

  const problems = [];
  let checked = 0;
  const css = fs.readFileSync(cssFile, "utf8");
  for (const match of css.matchAll(/url\((['"]?)([^)'"\s]+)\1\)/g)) {
    const value = match[2];
    if (/^(?:data:|https?:|\/\/)/i.test(value)) continue;
    checked += 1;
    const resolved = value.startsWith("/")
      ? resolveLocalPath(new URL(value, siteOrigin))
      : path.resolve(path.dirname(cssFile), value);
    if (!resolved || !fs.existsSync(resolved)) {
      problems.push({ file: cssFile, tag: "css", attribute: "url", value, reason: "missing CSS asset" });
    }
  }
  return { problems, checked };
}

function groupProblems(problems) {
  const grouped = new Map();
  for (const problem of problems) {
    const key = `${problem.value} -> ${problem.reason}`;
    const current = grouped.get(key) || { count: 0, examples: [] };
    current.count += 1;
    if (current.examples.length < 3) current.examples.push(path.relative(buildRoot, problem.file));
    grouped.set(key, current);
  }
  return grouped;
}

if (!fs.existsSync(buildRoot)) {
  console.error("build/ does not exist; run pnpm run build:static first.");
  process.exit(1);
}

const htmlFiles = collectHtmlFiles(buildRoot);
const htmlAudit = auditHtml(htmlFiles);
const cssAudit = auditCss();
const problems = [...htmlAudit.problems, ...cssAudit.problems];

console.log(
  `Audited ${htmlFiles.length} HTML pages and ${htmlAudit.checked + cssAudit.checked} local references.`,
);

if (problems.length > 0) {
  console.error(`Broken local references: ${problems.length}`);
  for (const [problem, details] of groupProblems(problems)) {
    console.error(`${details.count}x ${problem} (${details.examples.join(", ")})`);
  }
  process.exit(1);
}

console.log("Broken local references: 0");

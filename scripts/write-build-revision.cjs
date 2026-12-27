const fs = require("node:fs");
const path = require("node:path");
const { execFileSync } = require("node:child_process");

const repoRoot = path.resolve(__dirname, "..");
const buildRoot = path.join(repoRoot, "build");

function git(...args) {
  return execFileSync("git", args, { cwd: repoRoot, encoding: "utf8" }).trim();
}

function tryGit(...args) {
  try {
    return git(...args);
  } catch (_error) {
    return null;
  }
}

const rendererRevision =
  process.env.GITHUB_SHA ||
  process.env.FKR_RENDERER_REVISION ||
  tryGit("rev-parse", "HEAD") ||
  "unknown";
const contentRevision = process.env.FKR_CONTENT_REVISION || null;
const status = tryGit("status", "--porcelain");
const dirty = status === null ? null : status.length > 0;
const manifest = {
  schemaVersion: 1,
  rendererRevision,
  contentRevision,
  dirty,
};

fs.mkdirSync(buildRoot, { recursive: true });
fs.writeFileSync(
  path.join(buildRoot, "build-revision.json"),
  `${JSON.stringify(manifest, null, 2)}\n`,
);
console.log(`Wrote build/build-revision.json for ${rendererRevision}`);

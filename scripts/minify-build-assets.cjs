const fs = require("node:fs");
const path = require("node:path");
const { transformSync } = require("esbuild");

const repoRoot = path.resolve(__dirname, "..");
const buildRoot = path.join(repoRoot, "build");
const targets = [
  ["assets/css/style.css", "css"],
  ["assets/css/prism_nohover.css", "css"],
  ["assets/js/badger.js", "js"],
  ["assets/js/theme-prepaint.js", "js"],
];

let beforeBytes = 0;
let afterBytes = 0;
let count = 0;

for (const [relativePath, loader] of targets) {
  const filePath = path.join(buildRoot, relativePath);
  if (!fs.existsSync(filePath)) continue;

  const source = fs.readFileSync(filePath, "utf8");
  const result = transformSync(source, {
    loader,
    minify: true,
    legalComments: "none",
    target: "es2018",
    charset: "utf8",
  });
  fs.writeFileSync(filePath, result.code);
  beforeBytes += Buffer.byteLength(source);
  afterBytes += Buffer.byteLength(result.code);
  count += 1;
}

if (count === 0) {
  throw new Error(`No production assets found below ${buildRoot}; run the static renderer first.`);
}

const savedBytes = beforeBytes - afterBytes;
const reduction = beforeBytes > 0 ? ((savedBytes / beforeBytes) * 100).toFixed(1) : "0.0";
console.log(
  `Minified ${count} build asset(s): ${beforeBytes} -> ${afterBytes} bytes ` +
    `(${savedBytes} bytes / ${reduction}% smaller)`,
);

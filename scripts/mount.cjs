// Final pass on a freshly rendered root site. Do not rewrite quoted paths in prose.
const fs = require("node:fs");
const path = require("node:path");
const { prefix, base } = require("./site-url.cjs");
if (base === "https://fkr.dev") process.exit(0);
const root = path.resolve(__dirname, "../build");
const local = s => s.replace(/^\/(?!\/)/, prefix + "/")
  .replace(/^https:\/\/fkr\.dev\//, base + "/");
for (const name of fs.readdirSync(root, {recursive:true})) {
  const file = path.join(root, name);
  if (!fs.statSync(file).isFile()) continue;
  const edit = fn => fs.writeFileSync(file, fn(fs.readFileSync(file, "utf8")));
  if (name.endsWith(".html")) {
    edit(s => s.replace(/<(?:a|link|img|script|meta|source|video|audio|iframe|form|input)\b[^>]*>/gi,
      tag => tag.replace(/(\s(?:href|src|content|poster|action|srcset)=)"([^"]*)"/gi,
        (_, key, value) => key + '"' + (key.toLowerCase().includes("srcset")
          ? value.split(/,\s*/).map(local).join(", ") : local(value)) + '"')));
  } else if (name.endsWith(".css")) {
    edit(s => s.replace(/(url\(['"]?)\/(?!\/)/g, "$1"+prefix+"/"));
  } else if (name === "search-index.json") {
    edit(s => JSON.stringify(JSON.parse(s).map(doc => ({...doc, url:local(doc.url)}))));
  } else if (name === "image-variants.json") {
    edit(s => s.replace(/"\/(media|assets)\//g, '"'+prefix+'/$1/'));
  } else if (name === "assets/js/badger.js" || name === "assets/js/tex-chtml.js") {
    edit(s => s.replace(/"\/(assets\/|search-index\.json"|about")/g, '"'+prefix+'/$1'));
  } else if (["rss.xml","sitemap.xml","robots.txt"].includes(name)) {
    edit(s => s.replaceAll("https://fkr.dev/", base+"/"));
  }
}

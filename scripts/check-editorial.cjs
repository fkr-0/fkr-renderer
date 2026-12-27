const fs = require("node:fs");
const assert = require("node:assert/strict");
const { JSDOM } = require("jsdom");
const doc = new JSDOM(fs.readFileSync("build/writing/index.html", "utf8")).window.document;
assert.equal(doc.querySelectorAll(".writing h1").length, 1);
const essays = doc.querySelectorAll(".writing > article");
assert(essays.length > 0);
for (const essay of essays) {
  assert(essay.id && essay.querySelector("h2")?.textContent.trim());
  assert(essay.querySelector(".wr-lead")?.textContent.trim());
  assert(!essay.querySelector(".wr-lead article"));
}

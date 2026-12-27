const crypto = require("node:crypto");
const fs = require("node:fs");
const path = require("node:path");
const { execFileSync } = require("node:child_process");

const repoRoot = path.resolve(__dirname, "..");
const buildRoot = process.env.FKR_IMAGE_BUILD_ROOT
  ? path.resolve(process.env.FKR_IMAGE_BUILD_ROOT)
  : path.join(repoRoot, "build");
const cacheRoot = process.env.FKR_IMAGE_CACHE_ROOT
  ? path.resolve(process.env.FKR_IMAGE_CACHE_ROOT)
  : path.join(repoRoot, "target", "fkr-image-cache");
const imageSpaces = [
  { urlPrefix: "/media/", root: path.join(buildRoot, "media") },
  { urlPrefix: "/assets/blog/", root: path.join(buildRoot, "assets", "blog") },
];
const widths = [480, 960];
const thumbnailWidth = 320;
const siteOrigin = "https://fkr.dev";
const responsiveSizes = "(max-width: 600px) 100vw, (max-width: 1000px) 80vw, 970px";

let imageMagickMode;

function resolveImageMagickMode() {
  if (imageMagickMode) return imageMagickMode;

  try {
    execFileSync("magick", ["-version"], { stdio: "ignore" });
    imageMagickMode = "modern";
    return imageMagickMode;
  } catch (_modernError) {
    try {
      execFileSync("convert", ["-version"], { stdio: "ignore" });
      execFileSync("identify", ["-version"], { stdio: "ignore" });
      imageMagickMode = "legacy";
      return imageMagickMode;
    } catch (legacyError) {
      throw new Error(
        "Static image optimization requires ImageMagick 6 (`convert`/`identify`) or ImageMagick 7 (`magick`).",
        { cause: legacyError },
      );
    }
  }
}

function magick(...args) {
  if (resolveImageMagickMode() === "modern") {
    return execFileSync("magick", args, { encoding: "utf8" }).trim();
  }

  if (args[0] === "identify") {
    return execFileSync("identify", args.slice(1), { encoding: "utf8" }).trim();
  }
  return execFileSync("convert", args, { encoding: "utf8" }).trim();
}

function sha256File(file) {
  return crypto.createHash("sha256").update(fs.readFileSync(file)).digest("hex");
}

function safeBaseName(file) {
  return path.basename(file, path.extname(file)).replace(/[^A-Za-z0-9._-]+/g, "-");
}

function ensureWidthVariant(source, sourceHash, width) {
  const cacheFile = path.join(cacheRoot, `${sourceHash}-width-${width}-v3.webp`);
  if (!fs.existsSync(cacheFile)) {
    fs.mkdirSync(cacheRoot, { recursive: true });
    magick(
      source,
      "-auto-orient",
      "-strip",
      "-resize",
      `${width}x>`,
      "-quality",
      "80",
      cacheFile,
    );
  }
  return cacheFile;
}

function ensureThumbnail(source, sourceHash) {
  const cacheFile = path.join(cacheRoot, `${sourceHash}-thumb-${thumbnailWidth}-v2.webp`);
  if (!fs.existsSync(cacheFile)) {
    fs.mkdirSync(cacheRoot, { recursive: true });
    magick(
      source,
      "-auto-orient",
      "-strip",
      "-thumbnail",
      `${thumbnailWidth}x${thumbnailWidth}>`,
      "-quality",
      "76",
      cacheFile,
    );
  }
  return cacheFile;
}

function imageInfo(source) {
  const firstFrame = magick("identify", "-format", "%w %h\\n", source).split(/\r?\n/, 1)[0];
  const [width, height] = firstFrame.split(/\s+/).map(Number);
  return { width, height };
}

function ensureHeaderWebp() {
  const source = path.join(buildRoot, "assets", "header.jpg");
  if (!fs.existsSync(source)) return null;
  const sourceHash = sha256File(source);
  const cacheFile = path.join(cacheRoot, `${sourceHash}-header-v2.webp`);
  if (!fs.existsSync(cacheFile)) {
    fs.mkdirSync(cacheRoot, { recursive: true });
    magick(source, "-auto-orient", "-strip", "-resize", "1600x1600>", "-quality", "82", cacheFile);
  }
  const target = path.join(buildRoot, "assets", "header.webp");
  fs.copyFileSync(cacheFile, target);
  return { sourceUrl: "/assets/header.jpg", targetUrl: "/assets/header.webp" };
}

function imageSpaceForUrl(sourceUrl) {
  return imageSpaces.find((space) => sourceUrl.startsWith(space.urlPrefix)) || null;
}

function responsiveRootFor(space) {
  return path.join(space.root, ".responsive");
}

function responsiveUrlFor(space, filename) {
  return `${space.urlPrefix}.responsive/${filename}`;
}

function ensureResponsiveSet(sourceUrl) {
  const space = imageSpaceForUrl(sourceUrl);
  if (!space) return null;

  const relative = decodeURIComponent(sourceUrl.slice(space.urlPrefix.length));
  const pathSegments = relative.split(/[\\/]+/);
  if (
    !relative ||
    pathSegments.includes("..") ||
    pathSegments.includes(".responsive") ||
    path.isAbsolute(relative)
  ) {
    return null;
  }

  const source = path.join(space.root, ...pathSegments);
  if (!fs.existsSync(source) || !fs.statSync(source).isFile()) return null;
  if (!/\.(png|jpe?g|webp)$/i.test(source)) return null;

  const sourceHash = sha256File(source);
  const stem = `${safeBaseName(source)}-${sourceHash.slice(0, 10)}`;
  const sourceInfo = imageInfo(source);
  const responsiveRoot = responsiveRootFor(space);
  fs.mkdirSync(responsiveRoot, { recursive: true });
  const requestedWidths = [
    ...new Set([
      ...widths.filter((width) => width < sourceInfo.width),
      Math.min(widths.at(-1), sourceInfo.width),
    ]),
  ].sort((a, b) => a - b);
  const variants = requestedWidths.map((requestedWidth) => {
    const cacheFile = ensureWidthVariant(source, sourceHash, requestedWidth);
    const variantInfo = imageInfo(cacheFile);
    const filename = `${stem}-${variantInfo.width}.webp`;
    fs.copyFileSync(cacheFile, path.join(responsiveRoot, filename));
    return {
      width: variantInfo.width,
      height: variantInfo.height,
      url: responsiveUrlFor(space, filename),
    };
  });
  const thumbnailCache = ensureThumbnail(source, sourceHash);
  const thumbnailInfo = imageInfo(thumbnailCache);
  const thumbnailFilename = `${stem}-thumb.webp`;
  fs.copyFileSync(thumbnailCache, path.join(responsiveRoot, thumbnailFilename));
  return {
    sourceUrl,
    ...sourceInfo,
    thumbnail: {
      ...thumbnailInfo,
      url: responsiveUrlFor(space, thumbnailFilename),
    },
    variants,
  };
}

function walkHtml(root) {
  if (!fs.existsSync(root)) return [];
  const out = [];
  const stack = [root];
  while (stack.length) {
    const dir = stack.pop();
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) stack.push(full);
      else if (entry.isFile() && entry.name.endsWith(".html")) out.push(full);
    }
  }
  return out;
}

function walkOptimizableImages(space) {
  if (!fs.existsSync(space.root)) return [];
  const out = [];
  const stack = [space.root];
  const responsiveRoot = responsiveRootFor(space);
  while (stack.length) {
    const dir = stack.pop();
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        if (full !== responsiveRoot) stack.push(full);
      } else if (entry.isFile() && /\.(png|jpe?g|webp)$/i.test(entry.name)) {
        const relative = path.relative(space.root, full);
        const encoded = relative.split(path.sep).map(encodeURIComponent).join("/");
        out.push(`${space.urlPrefix}${encoded}`);
      }
    }
  }
  return out;
}

function appendIntrinsicDimensions(tag, width, height) {
  let dimensions = "";
  if (!/\bwidth=/i.test(tag)) dimensions += ` width="${Math.round(Number(width))}"`;
  if (!/\bheight=/i.test(tag)) dimensions += ` height="${Math.round(Number(height))}"`;
  if (!dimensions) return tag;
  return tag.replace(/(\s*\/?>)$/, `${dimensions}$1`);
}

function addIntrinsicDimensionsFromFixedStyle(tag) {
  const style = /\bstyle="([^"]*)"/i.exec(tag)?.[1];
  if (!style) return tag;

  const width = /(?:^|;)\s*width:\s*(\d+(?:\.\d+)?)px(?:;|$)/i.exec(style)?.[1];
  const height = /(?:^|;)\s*height:\s*(\d+(?:\.\d+)?)px(?:;|$)/i.exec(style)?.[1];
  if (!width || !height) return tag;
  return appendIntrinsicDimensions(tag, width, height);
}

function addIntrinsicDimensionsFromLocalSource(tag) {
  if (/\bwidth=/i.test(tag) && /\bheight=/i.test(tag)) return tag;
  const src = /\bsrc="([^"]+)"/i.exec(tag)?.[1];
  if (!src?.startsWith("/") || src.startsWith("//")) return tag;

  const relative = decodeURIComponent(src.replace(/^\/+/, ""));
  if (relative.split(/[\\/]+/).includes("..")) return tag;
  const source = path.join(buildRoot, relative);
  if (!fs.existsSync(source) || !fs.statSync(source).isFile()) return tag;
  if (!/\.(?:png|jpe?g|webp|gif|ico)$/i.test(source)) return tag;

  try {
    const { width, height } = imageInfo(source);
    return appendIntrinsicDimensions(tag, width, height);
  } catch (_error) {
    return tag;
  }
}

fs.mkdirSync(buildRoot, { recursive: true });
resolveImageMagickMode();

for (const space of imageSpaces) {
  fs.rmSync(responsiveRootFor(space), { recursive: true, force: true });
  if (fs.existsSync(space.root)) {
    fs.mkdirSync(responsiveRootFor(space), { recursive: true });
  }
}

const sets = new Map();
const headerVariant = ensureHeaderWebp();

function responsiveSet(sourceUrl) {
  let set = sets.get(sourceUrl);
  if (set === undefined) {
    set = ensureResponsiveSet(sourceUrl);
    sets.set(sourceUrl, set);
  }
  return set;
}

for (const space of imageSpaces) {
  for (const sourceUrl of walkOptimizableImages(space)) {
    responsiveSet(sourceUrl);
  }
}

function optimizedSocialImageUrl(url) {
  if (!url.startsWith(siteOrigin)) return url;
  const sourceUrl = url.slice(siteOrigin.length);
  if (!imageSpaceForUrl(sourceUrl)) return url;
  const set = responsiveSet(sourceUrl);
  const largestVariant = set?.variants.at(-1);
  return largestVariant ? `${siteOrigin}${largestVariant.url}` : url;
}

function rewriteSocialImages(html) {
  let rewritten = html.replace(
    /(<meta\s+(?:property="og:image"|name="twitter:image")\s+content=")([^"]+)("[^>]*>)/gi,
    (_tag, before, url, after) => `${before}${optimizedSocialImageUrl(url)}${after}`,
  );
  rewritten = rewritten.replace(
    /("image":"https:\/\/fkr\.dev)(\/(?:media|assets\/blog)\/[^"]+)(")/g,
    (_tag, before, sourceUrl, after) => {
      const set = responsiveSet(sourceUrl);
      const largestVariant = set?.variants.at(-1);
      return largestVariant
        ? `${before}${largestVariant.url}${after}`
        : `${before}${sourceUrl}${after}`;
    },
  );
  return rewritten;
}

function rewriteResponsiveImage(tag, before, src, after) {
  if (/\bdata-fkr-responsive-image=/i.test(tag)) return tag;
  const set = responsiveSet(src);
  if (!set) return tag;

  let attrs = `${before}src="${src}"${after}`
    .replace(/\s*\/\s*$/, "")
    .replace(/\s+srcset="[^"]*"/gi, "")
    .replace(/\s+sizes="[^"]*"/gi, "");
  if (!/\bwidth=/i.test(attrs)) attrs += ` width="${set.width}"`;
  if (!/\bheight=/i.test(attrs)) attrs += ` height="${set.height}"`;
  if (!/\bloading=/i.test(attrs)) attrs += ' loading="lazy"';
  if (!/\bdecoding=/i.test(attrs)) attrs += ' decoding="async"';
  attrs += ' data-fkr-responsive-image="1"';

  const srcset = set.variants.map((variant) => `${variant.url} ${variant.width}w`).join(", ");
  return (
    '<picture class="responsive-image" data-fkr-responsive-image="1">' +
    `<source type="image/webp" srcset="${srcset}" sizes="${responsiveSizes}" />` +
    `<img ${attrs.trim()} /></picture>`
  );
}

for (const htmlFile of walkHtml(buildRoot)) {
  const original = fs.readFileSync(htmlFile, "utf8");
  let rewritten = original.replace(
    /<img\b([^>]*?)\bsrc="(\/(?:media|assets\/blog)\/[^"]+)"([^>]*)>/gi,
    rewriteResponsiveImage,
  );
  rewritten = rewriteSocialImages(rewritten);
  if (headerVariant) {
    rewritten = rewritten.split(headerVariant.sourceUrl).join(headerVariant.targetUrl);
  }
  rewritten = rewritten.replace(/<img\b[^>]*>/gi, addIntrinsicDimensionsFromFixedStyle);
  rewritten = rewritten.replace(/<img\b[^>]*>/gi, addIntrinsicDimensionsFromLocalSource);
  if (rewritten !== original) fs.writeFileSync(htmlFile, rewritten);
}

const manifest = Object.fromEntries([...sets.entries()].filter(([, value]) => value));
fs.writeFileSync(
  path.join(buildRoot, "image-variants.json"),
  `${JSON.stringify(manifest, null, 2)}\n`,
);
console.log(
  `Optimized ${Object.keys(manifest).length} static content image(s)` +
    `${headerVariant ? " + header" : ""}; cache: ${cacheRoot}`,
);

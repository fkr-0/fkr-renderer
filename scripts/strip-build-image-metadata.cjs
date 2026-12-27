const fs = require("node:fs");
const path = require("node:path");
const { execFileSync } = require("node:child_process");

const repoRoot = path.resolve(__dirname, "..");
const buildRoot = path.resolve(process.env.FKR_BUILD_ROOT || path.join(repoRoot, "build"));
const blogAssetsRoot = path.join(buildRoot, "assets", "blog");
const supported = /\.(?:jpe?g|png|webp)$/i;

let imageMagickMode;

function resolveImageMagickMode() {
  if (imageMagickMode) return imageMagickMode;
  try {
    execFileSync("magick", ["-version"], { stdio: "ignore" });
    imageMagickMode = "modern";
  } catch (_modernError) {
    try {
      execFileSync("convert", ["-version"], { stdio: "ignore" });
      execFileSync("identify", ["-version"], { stdio: "ignore" });
      imageMagickMode = "legacy";
    } catch (legacyError) {
      throw new Error(
        "Blog image metadata stripping requires ImageMagick 6 (convert/identify) or ImageMagick 7 (magick).",
        { cause: legacyError },
      );
    }
  }
  return imageMagickMode;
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

function walkImages(root) {
  if (!fs.existsSync(root)) return [];
  const out = [];
  const stack = [root];
  while (stack.length) {
    const dir = stack.pop();
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) stack.push(full);
      else if (entry.isFile() && supported.test(entry.name)) out.push(full);
    }
  }
  return out.sort();
}

function imageInfo(file) {
  const firstFrame = magick("identify", "-format", "%w %h", file).split(/\s+/).map(Number);
  const [width, height] = firstFrame;
  if (!(width > 0 && height > 0)) {
    throw new Error(`Invalid sanitized image dimensions for ${file}`);
  }
  return { width, height };
}

function metadataProbe(file) {
  return magick(
    "identify",
    "-quiet",
    "-format",
    "%c\n%[EXIF:*]\n%[IPTC:*]\n%[XMP:*]",
    file,
  );
}

function transformArgs(source, target) {
  const ext = path.extname(source).toLowerCase();
  const args = [source, "-auto-orient", "-strip"];
  if (ext === ".jpg" || ext === ".jpeg") args.push("-quality", "92");
  else if (ext === ".webp") args.push("-quality", "90");
  args.push(target);
  return args;
}

function stripMetadata(file) {
  const ext = path.extname(file);
  const base = path.basename(file, ext);
  const tmp = path.join(path.dirname(file), `.${base}.metadata-strip-${process.pid}${ext}`);
  const stat = fs.statSync(file);

  try {
    magick(...transformArgs(file, tmp));
    imageInfo(tmp);
    const leakedMetadata = metadataProbe(tmp).trim();
    if (leakedMetadata) {
      throw new Error(`Metadata remained after stripping ${file}: ${leakedMetadata.slice(0, 200)}`);
    }
    fs.chmodSync(tmp, stat.mode);
    fs.renameSync(tmp, file);
  } catch (error) {
    fs.rmSync(tmp, { force: true });
    throw error;
  }
}

const images = walkImages(blogAssetsRoot);
if (images.length === 0) {
  console.log(`Stripped metadata from 0 blog image(s); no images under ${blogAssetsRoot}`);
  process.exit(0);
}

resolveImageMagickMode();
for (const image of images) stripMetadata(image);
console.log(`Stripped metadata from ${images.length} published blog image(s) under ${blogAssetsRoot}`);

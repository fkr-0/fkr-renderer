from pathlib import Path
import shutil
import sys

site = Path(sys.argv[1])
root = site / "public"
if root.is_symlink() or not root.is_dir():
    raise ValueError("Missing or linked public directory")
stage = Path("target/public")
if stage.exists():
    shutil.rmtree(stage)
shutil.copytree("resources", stage)
for path in site.rglob("*"):
    if ".git" in path.relative_to(site).parts:
        continue
    if path.is_file() and not path.is_relative_to(root):
        rel = path.relative_to(site)
        if str(rel) not in {"renderer.lock", ".github/workflows/pages.yml", ".gitignore",
                            "projects.edn", "art.edn", "site.edn", "posts.edn"} and path.suffix != ".md":
            raise ValueError(f"Only Markdown allowed for editorial files: {rel}")
    if path.is_symlink():
        raise ValueError(f"Linked input: {path}")
for path in root.rglob("*"):
    rel = path.relative_to(root)
    if any(part.startswith(".") for part in rel.parts):
        raise ValueError(f"Hidden file: {rel}")
    if path.is_dir():
        continue
    ext = path.suffix.lower()
    image = ext in {".jpg", ".jpeg", ".png", ".webp", ".avif", ".gif"}
    document = ext == ".pdf" and rel.parts[:2] == ("assets", "writing")
    allowed = (image and (rel.parts[0] == "media" or rel.parts[:2] in
                          {("assets", "blog"), ("assets", "writing"), ("assets", "projects")}))
    if not (allowed or document or str(rel) in {"assets/header.jpg", "assets/favicon.ico", "assets/key.asc"}):
        raise ValueError(f"Unsupported publication asset: {rel}")
    if str(rel) == "assets/key.asc" and not path.read_bytes().startswith(b"-----BEGIN PGP PUBLIC KEY BLOCK-----"):
        raise ValueError("Expected public key")
    if path.stat().st_size > (5000000 if document else 2500000):
        raise ValueError(f"Move oversized asset to media host: {rel}")
    dest = stage / rel
    if dest.exists():
        raise ValueError(f"Renderer asset collision: {rel}")
    dest.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(path, dest)

